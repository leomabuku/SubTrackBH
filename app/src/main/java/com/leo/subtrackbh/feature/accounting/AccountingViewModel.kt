package com.leo.subtrackbh.feature.accounting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.AccountEntity
import com.leo.subtrackbh.core.data.local.entity.AccountingTransactionEntity
import com.leo.subtrackbh.core.data.local.entity.AssetEntity
import com.leo.subtrackbh.core.data.local.entity.CreditNoteEntity
import com.leo.subtrackbh.core.data.local.entity.DailyClosingEntity
import com.leo.subtrackbh.core.data.local.entity.InvoiceEntity
import com.leo.subtrackbh.core.data.local.entity.MonthlyClosingEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentIntentEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentMethod
import com.leo.subtrackbh.core.data.local.entity.ReceiptEntity
import com.leo.subtrackbh.core.data.local.entity.ReconciliationSessionEntity
import com.leo.subtrackbh.core.data.local.entity.SupportTicketEntity
import com.leo.subtrackbh.core.data.repository.AccountingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AccountingUiState(
    val accounts: List<AccountEntity> = emptyList(),
    val transactions: List<AccountingTransactionEntity> = emptyList(),
    val invoices: List<InvoiceEntity> = emptyList(),
    val receipts: List<ReceiptEntity> = emptyList(),
    val creditNotes: List<CreditNoteEntity> = emptyList(),
    val dailyClosings: List<DailyClosingEntity> = emptyList(),
    val monthlyClosings: List<MonthlyClosingEntity> = emptyList(),
    val reconciliations: List<ReconciliationSessionEntity> = emptyList(),
    val assets: List<AssetEntity> = emptyList(),
    val tickets: List<SupportTicketEntity> = emptyList(),
    val paymentIntents: List<PaymentIntentEntity> = emptyList(),
    val message: String? = null
)

private data class AccountingLists(
    val accounts: List<AccountEntity>,
    val transactions: List<AccountingTransactionEntity>,
    val invoices: List<InvoiceEntity>,
    val receipts: List<ReceiptEntity>,
    val creditNotes: List<CreditNoteEntity>,
    val dailyClosings: List<DailyClosingEntity>,
    val monthlyClosings: List<MonthlyClosingEntity>,
    val reconciliations: List<ReconciliationSessionEntity>,
    val assets: List<AssetEntity>,
    val tickets: List<SupportTicketEntity>,
    val paymentIntents: List<PaymentIntentEntity>
)

class AccountingViewModel(
    private val accountingRepository: AccountingRepository
) : ViewModel() {
    private val notice = MutableStateFlow<String?>(null)

    private val lists =
        combine(
            accountingRepository.observeAccounts(),
            accountingRepository.observeTransactions(),
            accountingRepository.observeInvoices(),
            accountingRepository.observeReceipts(),
            accountingRepository.observeCreditNotes()
        ) { accounts: List<AccountEntity>, transactions: List<AccountingTransactionEntity>, invoices: List<InvoiceEntity>, receipts: List<ReceiptEntity>, creditNotes: List<CreditNoteEntity> ->
            PartialLists(accounts, transactions, invoices, receipts, creditNotes)
        }

    private val closingLists =
        combine(
            accountingRepository.observeDailyClosings(),
            accountingRepository.observeMonthlyClosings(),
            accountingRepository.observeReconciliationSessions()
        ) { daily: List<DailyClosingEntity>, monthly: List<MonthlyClosingEntity>, reconciliations: List<ReconciliationSessionEntity> ->
            ClosingLists(daily, monthly, reconciliations)
        }

    private val adminLists =
        combine(
            accountingRepository.observeAssets(),
            accountingRepository.observeSupportTickets(),
            accountingRepository.observePaymentIntents()
        ) { assets: List<AssetEntity>, tickets: List<SupportTicketEntity>, intents: List<PaymentIntentEntity> ->
            AdminLists(assets, tickets, intents)
        }

    val state: StateFlow<AccountingUiState> =
        combine(lists, closingLists, adminLists, notice) { first: PartialLists, second: ClosingLists, third: AdminLists, message: String? ->
            AccountingUiState(
                accounts = first.accounts,
                transactions = first.transactions,
                invoices = first.invoices,
                receipts = first.receipts,
                creditNotes = first.creditNotes,
                dailyClosings = second.dailyClosings,
                monthlyClosings = second.monthlyClosings,
                reconciliations = second.reconciliations,
                assets = third.assets,
                tickets = third.tickets,
                paymentIntents = third.paymentIntents,
                message = message
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AccountingUiState())

    init {
        viewModelScope.launch {
            accountingRepository.seedDefaultAccounts()
        }
    }

    fun closeToday() {
        viewModelScope.launch {
            accountingRepository.createDailyClosing(
                closingDate = DateUtils.todayStartMillis(),
                openingCash = 0.0,
                actualClosingBalance = 0.0,
                notes = "Generated from Accounting screen"
            )
            notice.value = "Daily closing created"
        }
    }

    fun closeCurrentMonth() {
        viewModelScope.launch {
            accountingRepository.createMonthlyClosing(
                atMillis = System.currentTimeMillis(),
                notes = "Generated from Accounting screen"
            )
            notice.value = "Monthly closing created"
        }
    }

    fun reconcileToday() {
        viewModelScope.launch {
            val start = DateUtils.todayStartMillis()
            accountingRepository.createReconciliation(
                startMillis = start,
                endMillis = DateUtils.addDays(start, 1) - 1,
                actuals = PaymentMethod.entries.associateWith { 0.0 }
            )
            notice.value = "Reconciliation session created"
        }
    }

    fun consumeMessage() {
        notice.value = null
    }

    private data class PartialLists(
        val accounts: List<AccountEntity>,
        val transactions: List<AccountingTransactionEntity>,
        val invoices: List<InvoiceEntity>,
        val receipts: List<ReceiptEntity>,
        val creditNotes: List<CreditNoteEntity>
    )

    private data class ClosingLists(
        val dailyClosings: List<DailyClosingEntity>,
        val monthlyClosings: List<MonthlyClosingEntity>,
        val reconciliations: List<ReconciliationSessionEntity>
    )

    private data class AdminLists(
        val assets: List<AssetEntity>,
        val tickets: List<SupportTicketEntity>,
        val paymentIntents: List<PaymentIntentEntity>
    )

    class Factory(
        private val accountingRepository: AccountingRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AccountingViewModel(accountingRepository) as T
    }
}
