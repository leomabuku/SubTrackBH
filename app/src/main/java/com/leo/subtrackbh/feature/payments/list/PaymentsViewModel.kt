package com.leo.subtrackbh.feature.payments.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.util.ValidationUtils
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentMethod
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.repository.AccountPostingService
import com.leo.subtrackbh.core.data.repository.PaymentRepository
import com.leo.subtrackbh.core.data.repository.PlanRepository
import com.leo.subtrackbh.core.data.repository.SubscriberRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PaymentSubscriberGroup(
    val subscriber: SubscriberEntity?,
    val payments: List<PaymentEntity>,
    val totalPaid: Double,
    val latestPaidAt: Long
)

data class PaymentLedgerRow(val payment: PaymentEntity, val subscriber: SubscriberEntity?)

data class PaymentEditState(
    val paymentId: Long = 0,
    val subscriberId: Long = 0,
    val subscriberName: String = "",
    val amount: String = "",
    val expectedAmount: String = "",
    val discountAmount: String = "",
    val discountReason: String = "",
    val method: PaymentMethod = PaymentMethod.CASH,
    val paidAtMillis: Long = DateUtils.todayStartMillis(),
    val paymentDateSpecified: Boolean = false,
    val reference: String = "",
    val periodLabel: String = "",
    val notes: String = "",
    val correctionReason: String = "",
    val errorMessage: String? = null
)

class PaymentsViewModel(
    private val paymentRepository: PaymentRepository,
    private val subscriberRepository: SubscriberRepository,
    private val planRepository: PlanRepository,
    private val postingService: AccountPostingService
) : ViewModel() {
    private val selectedMethod = MutableStateFlow<PaymentMethod?>(null)
    private val searchQuery = MutableStateFlow("")
    private val editStateFlow = MutableStateFlow<PaymentEditState?>(null)

    val methodFilter: StateFlow<PaymentMethod?> = selectedMethod
    val query: StateFlow<String> = searchQuery
    val editState: StateFlow<PaymentEditState?> = editStateFlow

    val groups: StateFlow<List<PaymentSubscriberGroup>> =
        combine(
            paymentRepository.observeAllPayments(),
            subscriberRepository.observeAllSubscribers(),
            selectedMethod
        ) { payments, subscribers, filter ->
            val subscriberById = subscribers.associateBy { it.id }
            payments
                .filter { filter == null || it.method == filter }
                .groupBy { it.subscriberId }
                .map { (subscriberId, subscriberPayments) ->
                    val sorted = subscriberPayments.sortedByDescending { it.paidAt }
                    PaymentSubscriberGroup(
                        subscriber = subscriberById[subscriberId],
                        payments = sorted,
                        totalPaid = sorted.filterNot { it.isVoided }.sumOf { it.amount },
                        latestPaidAt = sorted.maxOfOrNull { it.paidAt } ?: 0L
                    )
                }
                .sortedByDescending { it.latestPaidAt }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val ledgerRows: StateFlow<List<PaymentLedgerRow>> = combine(
        paymentRepository.observeAllPayments(),
        subscriberRepository.observeAllSubscribers(),
        selectedMethod,
        searchQuery
    ) { payments, subscribers, method, query ->
        val subscriberById = subscribers.associateBy { it.id }
        payments.asSequence()
            .filter { !it.isVoided && it.deletedAt == null }
            .filter { method == null || it.method == method }
            .map { PaymentLedgerRow(it, subscriberById[it.subscriberId]) }
            .filter { row ->
                query.isBlank() ||
                    row.subscriber?.fullName?.contains(query, true) == true ||
                    row.subscriber?.roomLabel?.contains(query, true) == true ||
                    row.payment.reference.contains(query, true)
            }
            .sortedWith(compareByDescending<PaymentLedgerRow> { it.payment.paidAt }.thenByDescending { it.payment.id })
            .toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun onMethodFilterChange(method: PaymentMethod?) {
        selectedMethod.value = method
    }

    fun onSearchQueryChange(value: String) { searchQuery.value = value }

    fun beginEdit(payment: PaymentEntity, subscriberName: String) {
        editStateFlow.value = PaymentEditState(
            paymentId = payment.id,
            subscriberId = payment.subscriberId,
            subscriberName = subscriberName,
            amount = moneyText(payment.amount),
            expectedAmount = moneyText(payment.expectedAmount),
            discountAmount = moneyText(payment.discountAmount),
            discountReason = payment.discountReason,
            method = payment.method,
            paidAtMillis = payment.paidAt,
            paymentDateSpecified = payment.paymentDateSpecified,
            reference = payment.reference,
            periodLabel = payment.periodLabel,
            notes = payment.notes
        )
    }

    fun cancelEdit() {
        editStateFlow.value = null
    }

    fun onEditAmountChange(value: String) = updateEdit { copy(amount = value, errorMessage = null) }

    fun onEditExpectedAmountChange(value: String) = updateEdit { copy(expectedAmount = value, errorMessage = null) }

    fun onEditDiscountAmountChange(value: String) = updateEdit { copy(discountAmount = value, errorMessage = null) }

    fun onEditDiscountReasonChange(value: String) = updateEdit { copy(discountReason = value, errorMessage = null) }

    fun onEditMethodChange(value: PaymentMethod) = updateEdit { copy(method = value, errorMessage = null) }

    fun onEditPaymentDateSelected(value: Long) =
        updateEdit { copy(paidAtMillis = DateUtils.startOfDayMillis(value), paymentDateSpecified = true, errorMessage = null) }

    fun clearEditPaymentDate() =
        updateEdit { copy(paidAtMillis = System.currentTimeMillis(), paymentDateSpecified = false, errorMessage = null) }

    fun onEditReferenceChange(value: String) = updateEdit { copy(reference = value, errorMessage = null) }

    fun onEditPeriodLabelChange(value: String) = updateEdit { copy(periodLabel = value, errorMessage = null) }

    fun onEditNotesChange(value: String) = updateEdit { copy(notes = value, errorMessage = null) }

    fun onEditCorrectionReasonChange(value: String) = updateEdit { copy(correctionReason = value, errorMessage = null) }

    fun voidPayment(paymentId: Long, reason: String, cancelLinkedSubscription: Boolean = false) {
        if (reason.isBlank()) return
        viewModelScope.launch {
            postingService.voidPayment(paymentId, reason.trim(), cancelLinkedSubscription)
        }
    }

    fun savePaymentEdit() {
        val state = editStateFlow.value ?: return
        val amountError = ValidationUtils.money(state.amount, "Amount paid")
        val expectedError = ValidationUtils.money(state.expectedAmount, "Expected amount")
        val discount = state.discountAmount.ifBlank { "0" }.toDoubleOrNull()
        when {
            amountError != null -> editStateFlow.value = state.copy(errorMessage = amountError)
            expectedError != null -> editStateFlow.value = state.copy(errorMessage = expectedError)
            discount == null || discount < 0.0 -> editStateFlow.value = state.copy(errorMessage = "Discount must be a valid non-negative amount")
            state.correctionReason.isBlank() -> editStateFlow.value = state.copy(errorMessage = "Enter a reason for this audited correction")
            else -> viewModelScope.launch {
                val existing = paymentRepository.getPaymentsBySubscriber(state.subscriberId)
                    .firstOrNull { it.id == state.paymentId }
                if (existing == null) {
                    editStateFlow.value = state.copy(errorMessage = "Payment record was not found")
                    return@launch
                }
                val amount = state.amount.toDouble()
                val expected = state.expectedAmount.toDouble()
                val netExpected = (expected - discount).coerceAtLeast(0.0)
                val balanceAfter = (netExpected - amount).coerceAtLeast(0.0)
                val subscriber = subscriberRepository.getSubscriberById(state.subscriberId)
                val plan = subscriber?.planId?.let { planRepository.getById(it) }
                postingService.correctPayment(
                    originalPaymentId = existing.id,
                    correctedPayment = existing.copy(
                        amount = amount,
                        expectedAmount = expected,
                        grossExpectedAmount = expected,
                        discountAmount = discount,
                        discountReason = state.discountReason.trim(),
                        netExpectedAmount = netExpected,
                        balanceAfter = balanceAfter,
                        method = state.method,
                        paidAt = if (state.paymentDateSpecified) state.paidAtMillis else System.currentTimeMillis(),
                        paymentDateSpecified = state.paymentDateSpecified,
                        reference = state.reference.trim(),
                        periodLabel = state.periodLabel.trim().ifBlank { existing.periodLabel },
                        notes = state.notes.trim()
                    ),
                    plan = plan,
                    reason = state.correctionReason.trim()
                )
                editStateFlow.value = null
            }
        }
    }

    private fun updateEdit(transform: PaymentEditState.() -> PaymentEditState) {
        editStateFlow.value = editStateFlow.value?.transform()
    }

    private fun moneyText(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

    class Factory(
        private val paymentRepository: PaymentRepository,
        private val subscriberRepository: SubscriberRepository,
        private val planRepository: PlanRepository,
        private val postingService: AccountPostingService
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            PaymentsViewModel(paymentRepository, subscriberRepository, planRepository, postingService) as T
    }
}
