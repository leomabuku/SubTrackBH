package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.*
import com.leo.subtrackbh.core.data.local.entity.*
import com.leo.subtrackbh.core.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.first
import java.util.Calendar

class AccountingRepository(
    private val transactionDao: AccountingTransactionDao,
    private val accountDao: AccountDao,
    private val invoiceDao: InvoiceDao,
    private val receiptDao: ReceiptDao,
    private val creditNoteDao: CreditNoteDao,
    private val closingDao: ClosingDao,
    private val reconciliationDao: ReconciliationDao,
    private val assetDao: AssetDao,
    private val supportTicketDao: SupportTicketDao,
    private val paymentIntegrationDao: PaymentIntegrationDao,
    private val numberRepository: DocumentNumberRepository
) {
    companion object {
        // Assets
        const val AC_CASH = "1000"
        const val AC_MOBILE_MONEY = "1010"
        const val AC_BANK = "1020"
        const val AC_RECEIVABLES = "1100"
        const val AC_EQUIPMENT = "1200"

        // Income
        const val AC_SUBSCRIPTION_REVENUE = "4000"
        const val AC_INSTALLATION_REVENUE = "4100"
        const val AC_DEVICE_FEE_REVENUE = "4200"
        const val AC_OTHER_REVENUE = "4900"

        // Expenses
        const val AC_STARLINK_EXPENSE = "5000"
        const val AC_HARDWARE_EXPENSE = "5100"
        const val AC_TRANSPORT_EXPENSE = "5200"
        const val AC_MAINTENANCE_EXPENSE = "5300"
        const val AC_POWER_EXPENSE = "5400"
        const val AC_MARKETING_EXPENSE = "5500"
        const val AC_COMMUNICATION_EXPENSE = "5600"
        const val AC_PROCESSING_FEES = "5700"

        // Adjustments
        const val AC_DISCOUNTS_ALLOWED = "6000"
        const val AC_DOWNTIME_CREDITS = "6100"
        const val AC_BAD_DEBTS = "6200"
        const val AC_REFUNDS = "6300"
        const val AC_OWNER_CONTRIBUTION = "7000"
        const val AC_OWNER_WITHDRAWAL = "7100"
    }

    fun observeTransactions(): Flow<List<AccountingTransactionEntity>> = transactionDao.getAll()
    fun observeAccounts(): Flow<List<AccountEntity>> = accountDao.getAll()
    fun observeInvoices(): Flow<List<InvoiceEntity>> = invoiceDao.getAll()
    fun observeReceipts(): Flow<List<ReceiptEntity>> = receiptDao.getAll()

    suspend fun getInvoicesBySubscriber(subscriberId: Long): List<InvoiceEntity> =
        invoiceDao.getBySubscriber(subscriberId).first()

    suspend fun getReceiptsBySubscriber(subscriberId: Long): List<ReceiptEntity> =
        receiptDao.getBySubscriber(subscriberId).first()
    fun observeCreditNotes(): Flow<List<CreditNoteEntity>> = creditNoteDao.getAll()
    fun observeDailyClosings(): Flow<List<DailyClosingEntity>> = closingDao.getDailyClosings()
    fun observeMonthlyClosings(): Flow<List<MonthlyClosingEntity>> = closingDao.getMonthlyClosings()
    fun observeReconciliationSessions(): Flow<List<ReconciliationSessionEntity>> = reconciliationDao.getSessions()
    fun observeAssets(): Flow<List<AssetEntity>> = assetDao.getAll()
    fun observeSupportTickets(): Flow<List<SupportTicketEntity>> = supportTicketDao.getAll()
    fun observePaymentIntents(): Flow<List<PaymentIntentEntity>> = paymentIntegrationDao.getAllIntents()

    fun getAllTransactions() = transactionDao.getAll()
    fun getAllAccounts() = accountDao.getAll()
    fun getActiveAccounts() = accountDao.getActive()

    suspend fun recordTransaction(
        type: AccountingTransactionType,
        amount: Double,
        debitAccountCode: String,
        creditAccountCode: String,
        description: String,
        subscriberId: Long? = null,
        invoiceId: Long? = null,
        receiptId: Long? = null,
        paymentId: Long? = null,
        expenseId: Long? = null,
        creditNoteId: Long? = null,
        reference: String = ""
    ): Long {
        val debitAccount = accountDao.getByCode(debitAccountCode) ?: throw IllegalArgumentException("Debit account $debitAccountCode not found")
        val creditAccount = accountDao.getByCode(creditAccountCode) ?: throw IllegalArgumentException("Credit account $creditAccountCode not found")
        
        val transactionNumber = numberRepository.nextTransactionNumber()
        
        val transaction = AccountingTransactionEntity(
            transactionNumber = transactionNumber,
            transactionType = type,
            amount = amount,
            debitAccountId = debitAccount.id,
            creditAccountId = creditAccount.id,
            description = description,
            subscriberId = subscriberId,
            invoiceId = invoiceId,
            receiptId = receiptId,
            paymentId = paymentId,
            expenseId = expenseId,
            creditNoteId = creditNoteId,
            reference = reference
        )
        
        return transactionDao.insert(transaction)
    }

    suspend fun getAccountByCode(code: String) = accountDao.getByCode(code)

    suspend fun createInvoice(
        subscriberId: Long,
        subscriptionWindowId: Long?,
        billingPeriodStart: Long,
        billingPeriodEnd: Long,
        grossAmount: Double,
        discountAmount: Double,
        dueAt: Long,
        notes: String
    ): InvoiceEntity {
        val invoiceNumber = numberRepository.nextInvoiceNumber()
        val netAmount = (grossAmount - discountAmount).coerceAtLeast(0.0)
        val invoice = InvoiceEntity(
            invoiceNumber = invoiceNumber,
            subscriberId = subscriberId,
            subscriptionWindowId = subscriptionWindowId,
            billingPeriodStart = billingPeriodStart,
            billingPeriodEnd = billingPeriodEnd,
            grossAmount = grossAmount,
            discountAmount = discountAmount,
            taxAmount = 0.0,
            netAmount = netAmount,
            amountPaid = 0.0,
            balance = netAmount,
            status = InvoiceStatus.ISSUED,
            dueAt = dueAt,
            notes = notes
        )
        val id = invoiceDao.insert(invoice)
        
        // Record Journal Entry
        // Debit Accounts Receivable (1100), Credit Subscription Revenue (4000)
        recordTransaction(
            type = AccountingTransactionType.INVOICE,
            amount = netAmount,
            debitAccountCode = AC_RECEIVABLES,
            creditAccountCode = AC_SUBSCRIPTION_REVENUE,
            description = "Invoice $invoiceNumber for period ${DateUtils.formatDate(billingPeriodStart)} to ${DateUtils.formatDate(billingPeriodEnd)}",
            subscriberId = subscriberId,
            invoiceId = id
        )
        
        return invoice.copy(id = id)
    }

    suspend fun createReceiptForPayment(
        payment: PaymentEntity,
        invoiceId: Long?
    ): ReceiptEntity {
        val receiptNumber = numberRepository.nextReceiptNumber()
        val receipt = ReceiptEntity(
            receiptNumber = receiptNumber,
            subscriberId = payment.subscriberId,
            paymentId = payment.id,
            invoiceId = invoiceId,
            amount = payment.amount,
            method = payment.method,
            receivedAt = payment.paidAt,
            balanceAfterPayment = payment.balanceAfter,
            reference = payment.reference,
            notes = payment.notes
        )
        val id = receiptDao.insert(receipt)
        
        // Record Journal Entry
        // Debit Cash/Bank/MoMo (from payment method), Credit Accounts Receivable (1100)
        val debitAccount = when (payment.method) {
            PaymentMethod.CASH -> AC_CASH
            PaymentMethod.BANK_TRANSFER -> AC_BANK
            else -> AC_MOBILE_MONEY
        }
        
        recordTransaction(
            type = AccountingTransactionType.PAYMENT,
            amount = payment.amount,
            debitAccountCode = debitAccount,
            creditAccountCode = AC_RECEIVABLES,
            description = "Payment received: ${payment.reference}",
            subscriberId = payment.subscriberId,
            paymentId = payment.id,
            invoiceId = invoiceId,
            receiptId = id
        )
        
        return receipt.copy(id = id)
    }

    suspend fun seedDefaultAccounts() {
        if (accountDao.getAll().first().isNotEmpty()) return

        val accounts = listOf(
            // Assets
            AccountEntity(code = "1000", name = "Cash", category = AccountCategory.ASSET, description = "Physical cash on hand"),
            AccountEntity(code = "1010", name = "Mobile Money", category = AccountCategory.ASSET, description = "Funds in mobile money accounts"),
            AccountEntity(code = "1020", name = "Bank", category = AccountCategory.ASSET, description = "Funds in bank accounts"),
            AccountEntity(code = "1100", name = "Accounts Receivable", category = AccountCategory.ASSET, description = "Money owed by subscribers"),
            AccountEntity(code = "1200", name = "Equipment", category = AccountCategory.ASSET, description = "Starlink dishes, routers, etc."),

            // Income
            AccountEntity(code = "4000", name = "Subscription Revenue", category = AccountCategory.INCOME, description = "Monthly subscriptions"),
            AccountEntity(code = "4100", name = "Installation Revenue", category = AccountCategory.INCOME, description = "Installation fees"),

            // Expenses
            AccountEntity(code = "5000", name = "Starlink Subscription Expense", category = AccountCategory.EXPENSE, description = "Service cost"),
            AccountEntity(code = "5700", name = "Payment Processing Fees", category = AccountCategory.EXPENSE, description = "Mobile money fees")
        )

        accounts.forEach { accountDao.insert(it) }
    }

    suspend fun createDailyClosing(
        closingDate: Long,
        openingCash: Double,
        actualClosingBalance: Double,
        notes: String
    ) {
        val closing = DailyClosingEntity(
            closingDate = closingDate,
            openingCash = openingCash,
            actualClosingBalance = actualClosingBalance,
            notes = notes,
            status = ClosingStatus.CLOSED
        )
        closingDao.insertDaily(closing)
    }

    suspend fun createMonthlyClosing(
        atMillis: Long,
        notes: String
    ) {
        val calendar = Calendar.getInstance().apply { timeInMillis = atMillis }
        val closing = MonthlyClosingEntity(
            year = calendar.get(Calendar.YEAR),
            month = calendar.get(Calendar.MONTH) + 1,
            notes = notes,
            status = ClosingStatus.CLOSED
        )
        closingDao.insertMonthly(closing)
    }

    suspend fun createReconciliation(
        startMillis: Long,
        endMillis: Long,
        actuals: Map<PaymentMethod, Double>
    ) {
        val session = ReconciliationSessionEntity(
            startDate = startMillis,
            endDate = endMillis,
            notes = "Actuals: $actuals"
        )
        reconciliationDao.insertSession(session)
    }
}
