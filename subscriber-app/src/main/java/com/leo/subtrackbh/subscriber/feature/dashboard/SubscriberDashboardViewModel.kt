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

data class SubscriberDashboardUiState(
    val subscriber: SubscriberEntity? = null,
    val payments: List<PaymentEntity> = emptyList(),
    val invoices: List<InvoiceEntity> = emptyList(),
    val receipts: List<ReceiptEntity> = emptyList(),
    val windows: List<SubscriptionWindowEntity> = emptyList(),
    val tickets: List<SupportTicketEntity> = emptyList(),
    val ticketMessage: String = "",
    val ticketCategory: SupportTicketCategory = SupportTicketCategory.INTERNET_DOWN,
    val message: String? = null,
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
    private val cloudRepository: SubscriberCloudRepository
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

    val state: StateFlow<SubscriberDashboardUiState> = combine(data, form) { snapshot, current ->
        current.copy(
            subscriber = snapshot.subscriber,
            payments = snapshot.payments.filter { it.isConfirmed && !it.isVoided && it.deletedAt == null },
            invoices = snapshot.invoices.filter { !it.isVoided && it.deletedAt == null },
            receipts = snapshot.receipts.filter { !it.isVoided && it.deletedAt == null },
            windows = snapshot.windows.filter { it.deletedAt == null }.sortedByDescending { it.startDateMillis },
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
        val amount = current.invoices.firstOrNull { it.balance > 0.0 }?.balance ?: 0.0
        form.value = form.value.copy(
            message = if (amount <= 0.0) {
                "There is no payable balance on this account."
            } else {
                "${channel.name.replace('_', ' ')} selected. Live checkout will open after the Lenco merchant URL and credentials are configured."
            }
        )
    }

    class Factory(
        private val subscriberId: Long,
        private val subscriberRepository: SubscriberRepository,
        private val paymentDao: PaymentDao,
        private val invoiceDao: InvoiceDao,
        private val receiptDao: ReceiptDao,
        private val subscriptionWindowDao: SubscriptionWindowDao,
        private val supportTicketRepository: SupportTicketRepository,
        private val cloudRepository: SubscriberCloudRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SubscriberDashboardViewModel(subscriberId, subscriberRepository, paymentDao, invoiceDao, receiptDao, subscriptionWindowDao, supportTicketRepository, cloudRepository) as T
    }
}
