package com.leo.subtrackbh.subscriber.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.data.local.dao.InvoiceDao
import com.leo.subtrackbh.core.data.local.dao.PaymentDao
import com.leo.subtrackbh.core.data.local.dao.ReceiptDao
import com.leo.subtrackbh.core.data.local.dao.SubscriptionWindowDao
import com.leo.subtrackbh.core.data.local.entity.*
import com.leo.subtrackbh.core.data.repository.SubscriberRepository
import com.leo.subtrackbh.core.data.repository.SupportTicketRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import com.leo.subtrackbh.subscriber.data.cloud.SubscriberCloudRepository
import com.leo.subtrackbh.core.domain.subscriber.SubscriberAccountState
import com.leo.subtrackbh.core.domain.subscriber.SubscriberAccountStatePolicy
import com.leo.subtrackbh.core.util.DayBoundaryTicker
import com.leo.subtrackbh.subscriber.payments.PaymentApiClient
import kotlinx.coroutines.delay
import java.math.BigDecimal
import java.math.RoundingMode

data class SubscriberDashboardUiState(
    val subscriber: SubscriberEntity? = null,
    val payments: List<PaymentEntity> = emptyList(),
    val invoices: List<InvoiceEntity> = emptyList(),
    val receipts: List<ReceiptEntity> = emptyList(),
    val windows: List<SubscriptionWindowEntity> = emptyList(),
    val accountState: SubscriberAccountState? = null,
    val tickets: List<SupportTicketEntity> = emptyList(),
    val ticketMessage: String = "",
    val ticketCategory: SupportTicketCategory = SupportTicketCategory.INTERNET_DOWN,
    val message: String? = null,
    val isPaymentProcessing: Boolean = false,
    val activePaymentStatus: String? = null,
    val isLoading: Boolean = true
)

class SubscriberDashboardViewModel(
    private val subscriberId: Long,
    subscriberRepository: SubscriberRepository,
    paymentDao: PaymentDao,
    invoiceDao: InvoiceDao,
    receiptDao: ReceiptDao,
    subscriptionWindowDao: SubscriptionWindowDao,
    private val supportTicketRepository: SupportTicketRepository,
    private val cloudRepository: SubscriberCloudRepository,
    private val paymentApiClient: PaymentApiClient
) : ViewModel() {
    private val form = MutableStateFlow(SubscriberDashboardUiState())

    private data class DataSnapshot(
        val subscriber: SubscriberEntity?,
        val payments: List<PaymentEntity>,
        val invoices: List<InvoiceEntity>,
        val receipts: List<ReceiptEntity>,
        val windows: List<SubscriptionWindowEntity>,
        val tickets: List<SupportTicketEntity>
    )

    private val baseData = combine(
        subscriberRepository.observeSubscriber(subscriberId),
        paymentDao.observeBySubscriber(subscriberId),
        invoiceDao.getBySubscriber(subscriberId),
        receiptDao.getBySubscriber(subscriberId),
        supportTicketRepository.getTicketsBySubscriber(subscriberId)
    ) { subscriber, payments, invoices, receipts, tickets ->
        DataSnapshot(subscriber, payments, invoices, receipts, emptyList(), tickets)
    }
    private val data = combine(baseData, subscriptionWindowDao.observeBySubscriber(subscriberId)) { base, windows ->
        base.copy(windows = windows)
    }

    private val timedData = combine(data, DayBoundaryTicker.flow()) { snapshot, now -> snapshot to now }

    val state: StateFlow<SubscriberDashboardUiState> = combine(timedData, form) { timed, current ->
        val (snapshot, now) = timed
        val visibleWindows = snapshot.windows.filter { !it.isVoided && it.deletedAt == null }.sortedByDescending { it.startDateMillis }
        current.copy(
            subscriber = snapshot.subscriber,
            payments = snapshot.payments.filter { it.isConfirmed && !it.isVoided && it.deletedAt == null },
            invoices = snapshot.invoices.filter { !it.isVoided && it.deletedAt == null },
            receipts = snapshot.receipts.filter { !it.isVoided && it.deletedAt == null },
            windows = visibleWindows,
            accountState = snapshot.subscriber?.let { SubscriberAccountStatePolicy.resolve(it, visibleWindows, now) },
            tickets = snapshot.tickets,
            isLoading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SubscriberDashboardUiState())

    fun onTicketMessageChange(value: String) { form.value = form.value.copy(ticketMessage = value, message = null) }
    fun onTicketCategoryChange(value: SupportTicketCategory) { form.value = form.value.copy(ticketCategory = value, message = null) }

    fun submitTicket() {
        val current = form.value
        if (current.ticketMessage.isBlank()) {
            form.value = current.copy(message = "Describe the issue before sending")
            return
        }
        viewModelScope.launch {
            val ticket = SupportTicketEntity(
                    subscriberId = subscriberId,
                    category = current.ticketCategory,
                    priority = if (current.ticketCategory == SupportTicketCategory.INTERNET_DOWN) SupportTicketPriority.HIGH else SupportTicketPriority.NORMAL,
                    message = current.ticketMessage.trim(),
                    remoteId = com.leo.subtrackbh.core.util.RecordIds.new("TICKET")
                )
            supportTicketRepository.insertTicket(ticket)
            runCatching { cloudRepository.submitSupportTicket(subscriberId, ticket) }
                .onSuccess { form.value = current.copy(ticketMessage = "", message = "Support request sent") }
                .onFailure { form.value = current.copy(message = "Saved offline; cloud delivery will retry after reconnecting") }
        }
    }

    fun consumeMessage() { form.value = form.value.copy(message = null) }

    fun startPayment(channel: PaymentProvider) {
        val current = state.value
        if (current.subscriber?.lifecycleStatus == SubscriberLifecycleStatus.TERMINATED || current.subscriber?.isBillingLocked == true) {
            form.value = form.value.copy(message = "This account is terminated. Historical billing and support remain available, but new payments cannot be initiated.")
            return
        }
        if (channel !in setOf(PaymentProvider.MTN_MOMO, PaymentProvider.AIRTEL_MONEY, PaymentProvider.ZAMTEL, PaymentProvider.BANK_CARD)) {
            form.value = form.value.copy(message = "This payment channel is not available for in-app collection yet.")
            return
        }
        if (form.value.isPaymentProcessing) return
        if (!paymentApiClient.isConfigured) {
            form.value = form.value.copy(message = "The payment service URL has not been configured in this build.")
            return
        }
        val invoice = current.invoices.firstOrNull { it.balance > 0.005 }
        val subscriber = current.subscriber
        if (invoice == null) {
            form.value = form.value.copy(message = "There is no payable balance on this account.")
            return
        }
        if (subscriber?.remoteId.isNullOrBlank() || subscriber?.ownerId.isNullOrBlank() || invoice.remoteId.isNullOrBlank()) {
            form.value = form.value.copy(message = "Sync this account before starting an online payment.")
            return
        }
        if (subscriber.phoneNumber.isBlank()) {
            form.value = form.value.copy(message = "Add a mobile money phone number to this subscriber account first.")
            return
        }
        val amountMinor = BigDecimal.valueOf(invoice.balance)
            .setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()
        val idempotencyKey = "${channel.name}-${subscriber.remoteId}-${invoice.remoteId}-$amountMinor"

        viewModelScope.launch {
            form.value = form.value.copy(
                isPaymentProcessing = true,
                activePaymentStatus = "STARTING",
                message = "Contacting ${channel.name.replace('_', ' ')}..."
            )
            try {
                var latest = paymentApiClient.createPaymentIntent(
                    businessId = subscriber.ownerId!!,
                    subscriberRemoteId = subscriber.remoteId!!,
                    invoiceRemoteId = invoice.remoteId,
                    amountMinor = amountMinor,
                    channel = channel,
                    payerMsisdn = subscriber.phoneNumber,
                    idempotencyKey = idempotencyKey
                )
                form.value = form.value.copy(activePaymentStatus = latest.status, message = latest.promptMessage)
                for (attempt in 1..20) {
                    if (latest.status in setOf("SUCCESS", "FAILED", "CANCELLED", "TIMED_OUT", "REVIEW_REQUIRED", "REFUNDED")) break
                    delay(3_000)
                    latest = paymentApiClient.getPaymentIntent(latest.id)
                    form.value = form.value.copy(activePaymentStatus = latest.status)
                }
                when (latest.status) {
                    "SUCCESS" -> {
                        if (latest.liveMode) {
                            runCatching { cloudRepository.refreshForSignedInUser() }
                            form.value = form.value.copy(message = "Payment confirmed. Your receipt and account balance are updating.")
                        } else {
                            form.value = form.value.copy(message = "Sandbox payment test succeeded. No real money was collected and no receipt was posted.")
                        }
                    }
                    "FAILED", "CANCELLED", "TIMED_OUT" -> form.value = form.value.copy(
                        message = latest.failureReason ?: "Payment was not completed. You can try again."
                    )
                    "REVIEW_REQUIRED" -> form.value = form.value.copy(
                        message = "Payment needs manual review. Keep reference ${latest.checkoutReference}."
                    )
                    else -> form.value = form.value.copy(
                        message = "Payment is still pending. Reference: ${latest.checkoutReference}."
                    )
                }
            } catch (error: Exception) {
                form.value = form.value.copy(message = error.message ?: "Unable to start payment. Please try again.")
            } finally {
                form.value = form.value.copy(isPaymentProcessing = false)
            }
        }
    }

    class Factory(
        private val subscriberId: Long,
        private val subscriberRepository: SubscriberRepository,
        private val paymentDao: PaymentDao,
        private val invoiceDao: InvoiceDao,
        private val receiptDao: ReceiptDao,
        private val subscriptionWindowDao: SubscriptionWindowDao,
        private val supportTicketRepository: SupportTicketRepository,
        private val cloudRepository: SubscriberCloudRepository,
        private val paymentApiClient: PaymentApiClient
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SubscriberDashboardViewModel(subscriberId, subscriberRepository, paymentDao, invoiceDao, receiptDao, subscriptionWindowDao, supportTicketRepository, cloudRepository, paymentApiClient) as T
    }
}
