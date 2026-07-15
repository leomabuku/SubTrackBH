package com.leo.subtrackbh.feature.payments.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.data.local.entity.PaymentAllocationType
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentMethod
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.data.local.entity.WindowDateStatus
import com.leo.subtrackbh.core.data.repository.AccountingRepository
import com.leo.subtrackbh.core.data.repository.PaymentRepository
import com.leo.subtrackbh.core.data.repository.PlanRepository
import com.leo.subtrackbh.core.data.repository.SubscriberRepository
import com.leo.subtrackbh.core.data.repository.SubscriptionLedgerRepository
import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.util.ValidationUtils
import com.leo.subtrackbh.domain.billing.BillingCalculator
import com.leo.subtrackbh.domain.billing.SubscriptionLedger
import com.leo.subtrackbh.core.domain.billing.ManualPaymentPolicy
import com.leo.subtrackbh.core.domain.subscriber.SubscriberStatusPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RecordPaymentUiState(
    val selectedSubscriberId: Long? = null,
    val amount: String = "",
    val discountAmount: String = "",
    val discountReason: String = "",
    val method: PaymentMethod = PaymentMethod.CASH,
    val paymentDateMillis: Long = System.currentTimeMillis(),
    val paymentDateSpecified: Boolean = false,
    val reference: String = "",
    val notes: String = "",
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val saveSuccess: Boolean = false,
    val subscribers: List<SubscriberEntity> = emptyList(),
    val plans: List<PlanEntity> = emptyList()
)

class RecordPaymentViewModel(
    private val subscriberRepository: SubscriberRepository,
    private val planRepository: PlanRepository,
    private val paymentRepository: PaymentRepository,
    private val ledgerRepository: SubscriptionLedgerRepository,
    private val accountingRepository: AccountingRepository?,
    preselectedSubscriberId: Long? = null
) : ViewModel() {

    private val form = MutableStateFlow(RecordPaymentUiState(selectedSubscriberId = preselectedSubscriberId))

    val state: StateFlow<RecordPaymentUiState> = combine(
        form,
        subscriberRepository.observeAllSubscribers(),
        planRepository.observeAllPlans()
    ) { currentForm, subscribers, plans ->
        currentForm.copy(
            subscribers = subscribers.filter { it.deletedAt == null && !it.isBillingLocked },
            plans = plans
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), form.value)

    fun onSubscriberSelected(id: Long) {
        form.value = form.value.copy(selectedSubscriberId = id)
    }

    fun onAmountChange(amount: String) {
        form.value = form.value.copy(amount = amount)
    }

    fun onDiscountAmountChange(amount: String) {
        form.value = form.value.copy(discountAmount = amount)
    }

    fun onDiscountReasonChange(reason: String) {
        form.value = form.value.copy(discountReason = reason)
    }

    fun onMethodChange(method: PaymentMethod) {
        form.value = form.value.copy(method = method)
    }

    fun onPaymentDateSelected(millis: Long) {
        form.value = form.value.copy(
            paymentDateMillis = millis,
            paymentDateSpecified = true
        )
    }

    fun clearPaymentDate() {
        form.value = form.value.copy(
            paymentDateMillis = System.currentTimeMillis(),
            paymentDateSpecified = false
        )
    }

    fun onReferenceChange(reference: String) {
        form.value = form.value.copy(reference = reference)
    }

    fun onNotesChange(notes: String) {
        form.value = form.value.copy(notes = notes)
    }

    fun savePayment() {
        val current = form.value
        if (current.isSaving) return

        val subscriberId = current.selectedSubscriberId
        if (subscriberId == null) {
            form.value = current.copy(errorMessage = "Select a subscriber")
            return
        }
        val moneyError = ValidationUtils.money(current.amount, "Amount")
        if (moneyError != null) {
            form.value = current.copy(errorMessage = moneyError)
            return
        }
        val amount = current.amount.toDoubleOrNull() ?: 0.0
        val discountAmount = current.discountAmount.ifBlank { "0" }.toDoubleOrNull()
        if (discountAmount == null || discountAmount < 0.0) {
            form.value = current.copy(errorMessage = "Discount must be a valid non-negative amount")
            return
        }

        form.value = current.copy(isSaving = true, errorMessage = null)

        viewModelScope.launch {
            try {
                withContext(Dispatchers.Default) {
                    val subscriber = subscriberRepository.getSubscriberById(subscriberId)
                        ?: error("Subscriber not found")
                    require(!subscriber.isBillingLocked) { "Inactive subscribers are archived and cannot be billed" }
                    val plan = subscriber.planId?.let { planRepository.getById(it) }
                    val previousPayments = paymentRepository.getPaymentsBySubscriber(subscriberId)
                    val paidAt = if (current.paymentDateSpecified) current.paymentDateMillis else System.currentTimeMillis()
                    val existingWindows = ledgerRepository.getWindowsBySubscriber(subscriberId)
                    val summaryBefore = BillingCalculator.calculateSubscriberAccount(
                        subscriber = subscriber,
                        plan = plan,
                        payments = previousPayments,
                        windows = existingWindows,
                        nowMillis = paidAt
                    )
                    if (discountAmount > summaryBefore.amountExpected) {
                        throw IllegalArgumentException("Discount cannot exceed expected amount")
                    }
                    val requestedWindowStart = SubscriptionLedger.nextWindowStart(existingWindows, paidAt)
                    val wasDisconnected = subscriber.status in setOf(
                        SubscriberStatus.DISCONNECTED,
                        SubscriberStatus.DISCONNECTED_MANUALLY,
                        SubscriberStatus.SUSPENDED
                    )
                    val durationDays = (plan?.billingDurationDays ?: subscriber.billingDurationDays).coerceAtLeast(1)
                    val expiryWindow = ManualPaymentPolicy.calculateExpiry(
                        currentExpiryDateMillis = subscriber.nextDueDateMillis ?: subscriber.originalExpiryDateMillis,
                        storedStatus = subscriber.status,
                        durationDays = durationDays,
                        paymentDateMillis = paidAt
                    )
                    val isMonthly = false
                    val baseAmount = if (isMonthly) plan?.price ?: summaryBefore.amountExpected else BillingCalculator.effectivePlanPrice(plan?.price ?: summaryBefore.amountExpected, durationDays)
                    val carriedBalance = existingWindows.sumOf { it.balance.coerceAtLeast(0.0) }
                    val expectedAmount = carriedBalance + baseAmount
                    val netExpected = (expectedAmount - discountAmount).coerceAtLeast(0.0)
                    val balanceAfter = (netExpected - amount).coerceAtLeast(0.0)
                    val periodEnd = SubscriptionLedger.inclusiveEndDate(requestedWindowStart, durationDays, isMonthly)
                    val invoice = accountingRepository?.createInvoice(
                        subscriberId = subscriberId,
                        subscriptionWindowId = existingWindows.firstOrNull { it.startDateMillis == requestedWindowStart }?.id,
                        billingPeriodStart = requestedWindowStart,
                        billingPeriodEnd = periodEnd,
                        grossAmount = baseAmount,
                        discountAmount = discountAmount,
                        dueAt = periodEnd,
                        notes = current.notes.trim()
                    )
                    val payment = PaymentEntity(
                        subscriberId = subscriberId,
                        packageId = plan?.id,
                        invoiceId = invoice?.id,
                        amount = amount,
                        expectedAmount = expectedAmount,
                        grossExpectedAmount = baseAmount,
                        discountAmount = discountAmount,
                        discountReason = current.discountReason.trim(),
                        netExpectedAmount = netExpected,
                        periodStartMillis = requestedWindowStart,
                        periodEndMillis = periodEnd,
                        cycleDays = durationDays,
                        carriedBalanceBefore = carriedBalance,
                        balanceAfter = balanceAfter,
                        method = current.method,
                        reference = current.reference.trim(),
                        receivedBy = "Admin",
                        oldExpiryDateMillis = expiryWindow.oldExpiryDateMillis,
                        newExpiryDateMillis = expiryWindow.newExpiryDateMillis,
                        periodLabel = DateUtils.billingPeriodLabel(requestedWindowStart, periodEnd),
                        paidAt = paidAt,
                        paymentDateSpecified = current.paymentDateSpecified,
                        notes = current.notes.trim()
                    )
                    val paymentId = paymentRepository.insert(payment)
                    val savedPayment = payment.copy(id = paymentId)
                    accountingRepository?.createReceiptForPayment(savedPayment, invoiceId = invoice?.id)
                    val ledgerResult = ledgerRepository.recordPaymentAllocation(
                        subscriber = subscriber,
                        plan = plan,
                        payment = savedPayment,
                        paymentId = paymentId,
                        requestedStartMillis = if (wasDisconnected) paidAt else requestedWindowStart,
                        resumeFromPaymentDate = wasDisconnected
                    )
                    val currentSummaryAfterPayment = BillingCalculator.calculateSubscriberAccount(
                        subscriber = subscriber,
                        plan = plan,
                        payments = previousPayments + savedPayment,
                        windows = ledgerResult.windows
                    )
                    val purchasedWindow = ledgerResult.windows
                        .filter { it.source == com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowSource.PAYMENT }
                        .maxByOrNull { it.createdAt }
                    val nextExpiry = purchasedWindow?.endDateMillis
                        ?: subscriber.nextDueDateMillis
                        ?: subscriber.originalExpiryDateMillis
                    val nextStatus = if (wasDisconnected && purchasedWindow != null) {
                        SubscriberStatusPolicy.resolve(SubscriberStatus.ACTIVE, nextExpiry, paidAt)
                    } else {
                        SubscriberStatusPolicy.resolve(subscriber.status, nextExpiry, paidAt)
                    }
                    subscriberRepository.updateSubscriber(
                        subscriber.copy(
                            lastPaymentDateMillis = paidAt,
                            nextDueDateMillis = nextExpiry,
                            status = nextStatus,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
                form.value = form.value.copy(saveSuccess = true, isSaving = false)
            } catch (e: Exception) {
                form.value = form.value.copy(errorMessage = e.message ?: "Failed to save payment", isSaving = false)
            }
        }
    }

    fun consumeSaveSuccess() {
        form.value = form.value.copy(saveSuccess = false)
    }

    class Factory(
        private val subscriberRepository: SubscriberRepository,
        private val planRepository: PlanRepository,
        private val paymentRepository: PaymentRepository,
        private val ledgerRepository: SubscriptionLedgerRepository,
        private val accountingRepository: AccountingRepository?,
        private val preselectedSubscriberId: Long? = null
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RecordPaymentViewModel(subscriberRepository, planRepository, paymentRepository, ledgerRepository, accountingRepository, preselectedSubscriberId) as T
        }
    }
}
