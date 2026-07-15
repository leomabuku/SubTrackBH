package com.leo.subtrackbh.subscriber.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.subscriber.data.LoginResult
import com.leo.subtrackbh.subscriber.data.SubscriberAccountEntity
import com.leo.subtrackbh.subscriber.data.SubscriberInvoiceEntity
import com.leo.subtrackbh.subscriber.data.SubscriberNotificationEntity
import com.leo.subtrackbh.subscriber.data.SubscriberPaymentEntity
import com.leo.subtrackbh.subscriber.data.SubscriberPaymentIntentEntity
import com.leo.subtrackbh.subscriber.data.SubscriberReceiptEntity
import com.leo.subtrackbh.subscriber.data.SubscriberRepository
import com.leo.subtrackbh.subscriber.data.SubscriberSupportTicketEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SubscriberUiState(
    val phone: String = "",
    val pin: String = "",
    val newPin: String = "",
    val confirmPin: String = "",
    val loggedInSubscriberId: Long? = null,
    val forcePinChangeSubscriberId: Long? = null,
    val account: SubscriberAccountEntity? = null,
    val invoices: List<SubscriberInvoiceEntity> = emptyList(),
    val receipts: List<SubscriberReceiptEntity> = emptyList(),
    val payments: List<SubscriberPaymentEntity> = emptyList(),
    val notifications: List<SubscriberNotificationEntity> = emptyList(),
    val tickets: List<SubscriberSupportTicketEntity> = emptyList(),
    val paymentIntents: List<SubscriberPaymentIntentEntity> = emptyList(),
    val ticketMessage: String = "",
    val message: String? = null
)

private data class SubscriberLists(
    val invoices: List<SubscriberInvoiceEntity>,
    val receipts: List<SubscriberReceiptEntity>,
    val payments: List<SubscriberPaymentEntity>,
    val notifications: List<SubscriberNotificationEntity>,
    val tickets: List<SubscriberSupportTicketEntity>,
    val paymentIntents: List<SubscriberPaymentIntentEntity>
)

class SubscriberViewModel(
    private val repository: SubscriberRepository
) : ViewModel() {
    private val form = MutableStateFlow(SubscriberUiState())

    private val accountFlow =
        form.flatMapLatest { state ->
            state.loggedInSubscriberId?.let(repository::observeAccount) ?: flowOf(null)
        }

    private val listFlow =
        form.flatMapLatest { state ->
            val id = state.loggedInSubscriberId
            if (id == null) {
                flowOf(SubscriberLists(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()))
            } else {
                combine(
                    repository.observeInvoices(id),
                    repository.observeReceipts(id),
                    repository.observePayments(id),
                    repository.observeNotifications(id),
                    repository.observeTickets(id)
                ) { invoices, receipts, payments, notifications, tickets ->
                    PartialSubscriberLists(invoices, receipts, payments, notifications, tickets)
                }.flatMapLatest { partial ->
                    repository.observePaymentIntents(id).let { intentsFlow ->
                        intentsFlow.flatMapLatest { intents ->
                            flowOf(
                                SubscriberLists(
                                    partial.invoices,
                                    partial.receipts,
                                    partial.payments,
                                    partial.notifications,
                                    partial.tickets,
                                    intents
                                )
                            )
                        }
                    }
                }
            }
        }

    val state: StateFlow<SubscriberUiState> =
        combine(form, accountFlow, listFlow) { current, account, lists ->
            current.copy(
                account = account,
                invoices = lists.invoices,
                receipts = lists.receipts,
                payments = lists.payments,
                notifications = lists.notifications,
                tickets = lists.tickets,
                paymentIntents = lists.paymentIntents
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SubscriberUiState())

    fun onPhoneChange(value: String) {
        form.value = form.value.copy(phone = value, message = null)
    }

    fun onPinChange(value: String) {
        form.value = form.value.copy(pin = value.filter { it.isDigit() }.take(6), message = null)
    }

    fun onNewPinChange(value: String) {
        form.value = form.value.copy(newPin = value.filter { it.isDigit() }.take(6), message = null)
    }

    fun onConfirmPinChange(value: String) {
        form.value = form.value.copy(confirmPin = value.filter { it.isDigit() }.take(6), message = null)
    }

    fun login() {
        val current = form.value
        viewModelScope.launch {
            when (val result = repository.login(current.phone, current.pin)) {
                is LoginResult.Unlocked -> form.value = current.copy(loggedInSubscriberId = result.subscriberId, message = null)
                is LoginResult.MustChangePin -> form.value = current.copy(forcePinChangeSubscriberId = result.subscriberId, message = "Please set a new PIN")
                is LoginResult.Error -> form.value = current.copy(message = result.message)
            }
        }
    }

    fun saveNewPin() {
        val current = form.value
        val id = current.forcePinChangeSubscriberId ?: return
        if (current.newPin != current.confirmPin) {
            form.value = current.copy(message = "PIN confirmation does not match")
            return
        }
        viewModelScope.launch {
            val error = repository.changePin(id, current.newPin)
            form.value = if (error == null) {
                current.copy(loggedInSubscriberId = id, forcePinChangeSubscriberId = null, message = "PIN changed")
            } else {
                current.copy(message = error)
            }
        }
    }

    fun onTicketMessageChange(value: String) {
        form.value = form.value.copy(ticketMessage = value, message = null)
    }

    fun submitTicket(category: String) {
        val current = form.value
        val id = current.loggedInSubscriberId ?: return
        if (current.ticketMessage.isBlank()) {
            form.value = current.copy(message = "Enter a message first")
            return
        }
        viewModelScope.launch {
            repository.createTicket(id, category, current.ticketMessage)
            form.value = current.copy(ticketMessage = "", message = "Request sent to admin")
        }
    }

    fun payNowPlaceholder() {
        val current = form.value
        val account = current.account ?: return
        viewModelScope.launch {
            repository.createMockPaymentIntent(
                subscriberId = account.id,
                invoiceId = current.invoices.firstOrNull { it.balance > 0.0 }?.id,
                amount = account.balance
            )
            form.value = current.copy(message = "Payment integration coming soon. No real payment was made.")
        }
    }

    fun signOut() {
        form.value = SubscriberUiState()
    }

    private data class PartialSubscriberLists(
        val invoices: List<SubscriberInvoiceEntity>,
        val receipts: List<SubscriberReceiptEntity>,
        val payments: List<SubscriberPaymentEntity>,
        val notifications: List<SubscriberNotificationEntity>,
        val tickets: List<SubscriberSupportTicketEntity>
    )

    class Factory(
        private val repository: SubscriberRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SubscriberViewModel(repository) as T
    }
}
