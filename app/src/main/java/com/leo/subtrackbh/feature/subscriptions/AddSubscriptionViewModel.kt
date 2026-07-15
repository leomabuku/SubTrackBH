package com.leo.subtrackbh.feature.subscriptions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.util.ValidationUtils
import com.leo.subtrackbh.core.data.local.entity.PaymentAllocationEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentAllocationType
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentMethod
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity
import com.leo.subtrackbh.core.data.local.entity.WindowDateStatus
import com.leo.subtrackbh.core.data.repository.PaymentRepository
import com.leo.subtrackbh.core.data.repository.PlanRepository
import com.leo.subtrackbh.core.data.repository.SubscriberRepository
import com.leo.subtrackbh.core.data.repository.SubscriptionLedgerRepository
import com.leo.subtrackbh.domain.billing.BillingCalculator
import com.leo.subtrackbh.domain.billing.SubscriptionLedger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AddSubscriptionUiState(
    val subscriberId: Long,
    val subscriber: SubscriberEntity? = null,
    val plans: List<PlanEntity> = emptyList(),
    val selectedPlanId: Long? = null,
    val existingWindows: List<SubscriptionWindowEntity> = emptyList(),
    val startDateMillis: Long = DateUtils.todayStartMillis(),
    val queueAfterExisting: Boolean = true,
    val reactivateSubscriber: Boolean = true,
    val amountPaid: String = "",
    val discountAmount: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val paymentDateMillis: Long = DateUtils.todayStartMillis(),
    val paymentDateSpecified: Boolean = false,
    val reference: String = "",
    val notes: String = "",
    val errorMessage: String? = null,
    val saveSuccess: Boolean = false
)

class AddSubscriptionViewModel(
    private val subscriberId: Long,
    private val subscriberRepository: SubscriberRepository,
    private val planRepository: PlanRepository,
    private val paymentRepository: PaymentRepository,
    private val ledgerRepository: SubscriptionLedgerRepository
) : ViewModel() {
    private val form = MutableStateFlow(AddSubscriptionUiState(subscriberId = subscriberId))

    val state: StateFlow<AddSubscriptionUiState> =
        combine(
            form,
            subscriberRepository.observeSubscriber(subscriberId),
            planRepository.observeAllPlans(),
            ledgerRepository.observeWindowsBySubscriber(subscriberId)
        ) { state, subscriber, plans, windows ->
            val selectedPlanId = state.selectedPlanId
                ?: subscriber?.planId
                ?: plans.firstOrNull { it.isActive }?.id
                ?: plans.firstOrNull()?.id
            state.copy(
                subscriber = subscriber,
                plans = plans,
                selectedPlanId = selectedPlanId,
                existingWindows = windows.map { SubscriptionLedger.withCalculatedStatuses(it) }
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = form.value
        )

    fun onPlanSelected(planId: Long) {
        form.value = form.value.copy(selectedPlanId = planId, errorMessage = null)
    }

    fun onStartDateSelected(millis: Long) {
        form.value = form.value.copy(startDateMillis = DateUtils.startOfDayMillis(millis), errorMessage = null)
    }

    fun onQueueAfterExistingChange(value: Boolean) {
        form.value = form.value.copy(queueAfterExisting = value, errorMessage = null)
    }

    fun onReactivateSubscriberChange(value: Boolean) {
        form.value = form.value.copy(reactivateSubscriber = value, errorMessage = null)
    }

    fun onAmountPaidChange(value: String) {
        form.value = form.value.copy(amountPaid = value, errorMessage = null)
    }

    fun onDiscountAmountChange(value: String) {
        form.value = form.value.copy(discountAmount = value, errorMessage = null)
    }

    fun onPaymentMethodChange(value: PaymentMethod) {
        form.value = form.value.copy(paymentMethod = value, errorMessage = null)
    }

    fun onPaymentDateSelected(value: Long) {
        form.value = form.value.copy(
            paymentDateMillis = DateUtils.startOfDayMillis(value),
            paymentDateSpecified = true,
            errorMessage = null
        )
    }

    fun clearPaymentDate() {
        form.value = form.value.copy(
            paymentDateMillis = DateUtils.todayStartMillis(),
            paymentDateSpecified = false,
            errorMessage = null
        )
    }

    fun onReferenceChange(value: String) {
        form.value = form.value.copy(reference = value, errorMessage = null)
    }

    fun onNotesChange(value: String) {
        form.value = form.value.copy(notes = value, errorMessage = null)
    }

    fun saveSubscription() {
        val current = state.value
        val subscriber = current.subscriber
        if (subscriber == null) {
            form.value = form.value.copy(errorMessage = "Subscriber not found")
            return
        }
        if (subscriber.isBillingLocked) {
            form.value = form.value.copy(errorMessage = "Inactive subscribers are archived and cannot receive new subscriptions")
            return
        }
        val plan = current.plans.firstOrNull { it.id == current.selectedPlanId }
        if (plan == null) {
            form.value = form.value.copy(errorMessage = "Select a plan")
            return
        }
        val amountPaid = current.amountPaid.ifBlank { "0" }.toDoubleOrNull()
        if (amountPaid == null || amountPaid < 0.0) {
            form.value = form.value.copy(errorMessage = "Amount paid must be a valid non-negative amount")
            return
        }
        val discountAmount = current.discountAmount.ifBlank { "0" }.toDoubleOrNull()
        if (discountAmount == null || discountAmount < 0.0) {
            form.value = form.value.copy(errorMessage = "Discount must be a valid non-negative amount")
            return
        }
        val expectedAmount = BillingCalculator.effectivePlanPrice(plan.price, plan.billingDurationDays)
        if (discountAmount > expectedAmount) {
            form.value = form.value.copy(errorMessage = "Discount cannot exceed the plan price")
            return
        }
        current.amountPaid.takeIf { it.isNotBlank() }?.let { amount ->
            ValidationUtils.money(amount, "Amount paid")?.let { error ->
                form.value = form.value.copy(errorMessage = error)
                return
            }
        }

        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                val window = ledgerRepository.createManualWindow(
                    subscriber = subscriber,
                    plan = plan,
                    requestedStartMillis = current.startDateMillis,
                    queueAfterExisting = current.queueAfterExisting,
                    amountPaid = amountPaid,
                    discountAmount = discountAmount,
                    notes = current.notes.trim(),
                    nowMillis = now
                )
                if (amountPaid > 0.0) {
                    val paidAt = if (current.paymentDateSpecified) current.paymentDateMillis else now
                    val payment = PaymentEntity(
                        subscriberId = subscriber.id,
                        amount = amountPaid,
                        expectedAmount = expectedAmount,
                        grossExpectedAmount = expectedAmount,
                        discountAmount = discountAmount,
                        netExpectedAmount = (expectedAmount - discountAmount).coerceAtLeast(0.0),
                        periodStartMillis = window.startDateMillis,
                        periodEndMillis = window.endDateMillis,
                        cycleDays = window.durationDays,
                        carriedBalanceBefore = 0.0,
                        balanceAfter = window.balance,
                        method = current.paymentMethod,
                        reference = current.reference.trim(),
                        periodLabel = SubscriptionLedger.humanCycle(window),
                        paidAt = paidAt,
                        paymentDateSpecified = current.paymentDateSpecified,
                        notes = current.notes.trim()
                    )
                    val paymentId = paymentRepository.insert(payment)
                    ledgerRepository.saveAllocations(
                        listOf(
                            PaymentAllocationEntity(
                                subscriberId = subscriber.id,
                                paymentId = paymentId,
                                subscriptionWindowId = window.id,
                                allocationType = PaymentAllocationType.NEW_SUBSCRIPTION,
                                amount = amountPaid,
                                notes = "Manual subscription payment for ${SubscriptionLedger.humanCycle(window)}"
                            )
                        )
                    )
                }
                val updatedWindows = (current.existingWindows + window)
                    .map { SubscriptionLedger.withCalculatedStatuses(it, now) }
                val nextStatus = if (!current.reactivateSubscriber &&
                    subscriber.status in setOf(SubscriberStatus.SUSPENDED, SubscriberStatus.DISCONNECTED)
                ) {
                    subscriber.status
                } else {
                    when {
                        updatedWindows.any { it.dateStatus == WindowDateStatus.ACTIVE } -> SubscriberStatus.ACTIVE
                        updatedWindows.any { it.dateStatus == WindowDateStatus.OVERDUE } -> SubscriberStatus.OVERDUE
                        else -> SubscriberStatus.PENDING
                    }
                }
                subscriberRepository.updateSubscriber(
                    subscriber.copy(
                        planId = plan.id,
                        subscriptionStartDateMillis = minOf(subscriber.subscriptionStartDateMillis, window.startDateMillis),
                        originalExpiryDateMillis = subscriber.originalExpiryDateMillis ?: window.endDateMillis,
                        nextDueDateMillis = updatedWindows.maxOfOrNull { it.endDateMillis } ?: window.endDateMillis,
                        lastPaymentDateMillis = if (amountPaid > 0.0) {
                            if (current.paymentDateSpecified) current.paymentDateMillis else now
                        } else {
                            subscriber.lastPaymentDateMillis
                        },
                        billingDurationDays = plan.billingDurationDays,
                        status = nextStatus,
                        updatedAt = now
                    )
                )
                form.value = form.value.copy(saveSuccess = true)
            } catch (error: Exception) {
                form.value = form.value.copy(errorMessage = error.message ?: "Failed to add subscription")
            }
        }
    }

    fun consumeSaveSuccess() {
        form.value = form.value.copy(saveSuccess = false)
    }

    class Factory(
        private val subscriberId: Long,
        private val subscriberRepository: SubscriberRepository,
        private val planRepository: PlanRepository,
        private val paymentRepository: PaymentRepository,
        private val ledgerRepository: SubscriptionLedgerRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AddSubscriptionViewModel(
                subscriberId = subscriberId,
                subscriberRepository = subscriberRepository,
                planRepository = planRepository,
                paymentRepository = paymentRepository,
                ledgerRepository = ledgerRepository
            ) as T
    }
}
