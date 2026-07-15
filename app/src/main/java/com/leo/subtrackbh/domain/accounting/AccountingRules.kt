package com.leo.subtrackbh.domain.accounting

import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.AccountEntity
import com.leo.subtrackbh.core.data.local.entity.AccountingTransactionEntity
import com.leo.subtrackbh.core.data.local.entity.AccountingTransactionType
import com.leo.subtrackbh.core.data.local.entity.CreditNoteEntity
import com.leo.subtrackbh.core.data.local.entity.CreditNoteSource
import com.leo.subtrackbh.core.data.local.entity.DocumentNumberType
import com.leo.subtrackbh.core.data.local.entity.InvoiceEntity
import com.leo.subtrackbh.core.data.local.entity.InvoiceStatus
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentIntentStatus
import com.leo.subtrackbh.core.data.local.entity.PaymentMethod
import java.time.Instant
import java.time.ZoneId

object AccountCodes {
    const val CASH = "1000"
    const val MOBILE_MONEY = "1010"
    const val BANK = "1020"
    const val ACCOUNTS_RECEIVABLE = "1100"
    const val EQUIPMENT = "1200"
    const val SUBSCRIPTION_REVENUE = "4000"
    const val INSTALLATION_REVENUE = "4010"
    const val DEVICE_FEE_REVENUE = "4020"
    const val OTHER_REVENUE = "4090"
    const val STARLINK_EXPENSE = "5000"
    const val ROUTER_EQUIPMENT_EXPENSE = "5010"
    const val TRANSPORT_EXPENSE = "5020"
    const val MAINTENANCE_EXPENSE = "5030"
    const val POWER_BACKUP_EXPENSE = "5040"
    const val MARKETING_EXPENSE = "5050"
    const val COMMUNICATION_EXPENSE = "5060"
    const val PAYMENT_PROCESSING_FEES = "5070"
    const val DISCOUNTS_ALLOWED = "6000"
    const val DOWNTIME_CREDITS = "6010"
    const val BAD_DEBTS = "6020"
    const val REFUNDS = "6030"
    const val OWNER_CONTRIBUTION = "7000"
    const val OWNER_WITHDRAWAL = "7010"
}

data class JournalEntryDraft(
    val transactionType: AccountingTransactionType,
    val amount: Double,
    val debitAccountCode: String,
    val creditAccountCode: String,
    val description: String,
    val reference: String = ""
)

object AccountingRules {
    fun invoice(invoiceNumber: String, amount: Double): JournalEntryDraft =
        JournalEntryDraft(
            transactionType = AccountingTransactionType.INVOICE,
            amount = amount.coerceAtLeast(0.0),
            debitAccountCode = AccountCodes.ACCOUNTS_RECEIVABLE,
            creditAccountCode = AccountCodes.SUBSCRIPTION_REVENUE,
            description = "Invoice issued $invoiceNumber",
            reference = invoiceNumber
        )

    fun payment(receiptNumber: String, method: PaymentMethod, amount: Double): JournalEntryDraft =
        JournalEntryDraft(
            transactionType = AccountingTransactionType.PAYMENT,
            amount = amount.coerceAtLeast(0.0),
            debitAccountCode = cashAccountFor(method),
            creditAccountCode = AccountCodes.ACCOUNTS_RECEIVABLE,
            description = "Subscriber payment received $receiptNumber",
            reference = receiptNumber
        )

    fun expense(expenseNumber: String, paymentMethod: PaymentMethod, expenseAccountCode: String, amount: Double): JournalEntryDraft =
        JournalEntryDraft(
            transactionType = AccountingTransactionType.EXPENSE,
            amount = amount.coerceAtLeast(0.0),
            debitAccountCode = expenseAccountCode,
            creditAccountCode = cashAccountFor(paymentMethod),
            description = "Expense paid $expenseNumber",
            reference = expenseNumber
        )

    fun creditNote(noteNumber: String, source: CreditNoteSource, amount: Double): JournalEntryDraft =
        JournalEntryDraft(
            transactionType = AccountingTransactionType.CREDIT_NOTE,
            amount = amount.coerceAtLeast(0.0),
            debitAccountCode = when (source) {
                CreditNoteSource.DOWNTIME -> AccountCodes.DOWNTIME_CREDITS
                CreditNoteSource.DISCOUNT -> AccountCodes.DISCOUNTS_ALLOWED
                else -> AccountCodes.REFUNDS
            },
            creditAccountCode = AccountCodes.ACCOUNTS_RECEIVABLE,
            description = "Credit note $noteNumber",
            reference = noteNumber
        )

    fun ownerContribution(reference: String, method: PaymentMethod, amount: Double): JournalEntryDraft =
        JournalEntryDraft(
            transactionType = AccountingTransactionType.OWNER_CONTRIBUTION,
            amount = amount.coerceAtLeast(0.0),
            debitAccountCode = cashAccountFor(method),
            creditAccountCode = AccountCodes.OWNER_CONTRIBUTION,
            description = "Owner contribution",
            reference = reference
        )

    fun ownerWithdrawal(reference: String, method: PaymentMethod, amount: Double): JournalEntryDraft =
        JournalEntryDraft(
            transactionType = AccountingTransactionType.OWNER_WITHDRAWAL,
            amount = amount.coerceAtLeast(0.0),
            debitAccountCode = AccountCodes.OWNER_WITHDRAWAL,
            creditAccountCode = cashAccountFor(method),
            description = "Owner withdrawal",
            reference = reference
        )

    fun reversal(original: AccountingTransactionEntity, reversalNumber: String, reason: String): AccountingTransactionEntity =
        original.copy(
            id = 0,
            transactionNumber = reversalNumber,
            transactionType = AccountingTransactionType.REVERSAL,
            debitAccountId = original.creditAccountId,
            creditAccountId = original.debitAccountId,
            description = "Reversal of ${original.transactionNumber}",
            reference = original.transactionNumber,
            transactionDate = System.currentTimeMillis(),
            isReversed = false,
            reversalOfTransactionId = original.id,
            voidReason = reason,
            remoteId = null,
            syncStatus = com.leo.subtrackbh.core.data.local.entity.SyncState.PENDING_SYNC,
            lastSyncedAt = null,
            deletedAt = null,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )

    fun cashAccountFor(method: PaymentMethod): String =
        when (method) {
            PaymentMethod.CASH -> AccountCodes.CASH
            PaymentMethod.BANK_TRANSFER -> AccountCodes.BANK
            PaymentMethod.MOBILE_MONEY,
            PaymentMethod.AIRTEL_MONEY,
            PaymentMethod.MTN_MONEY,
            PaymentMethod.ZAMTEL_MONEY,
            PaymentMethod.OTHER -> AccountCodes.MOBILE_MONEY
        }
}

object DocumentNumberFormatter {
    fun format(type: DocumentNumberType, year: Int, sequence: Int): String =
        "${type.name}-$year-${sequence.toString().padStart(6, '0')}"

    fun yearFor(millis: Long = System.currentTimeMillis()): Int =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).year
}

object InvoiceStatusCalculator {
    fun applyPayment(invoice: InvoiceEntity, paymentAmount: Double, nowMillis: Long = System.currentTimeMillis()): InvoiceEntity {
        val nextPaid = (invoice.amountPaid + paymentAmount.coerceAtLeast(0.0)).coerceAtMost(invoice.netAmount)
        val nextBalance = (invoice.netAmount - nextPaid).coerceAtLeast(0.0)
        val nextStatus = when {
            invoice.status == InvoiceStatus.CANCELLED -> InvoiceStatus.CANCELLED
            nextBalance <= 0.0 -> InvoiceStatus.PAID
            nextPaid > 0.0 -> InvoiceStatus.PARTIAL
            nowMillis > invoice.dueAt -> InvoiceStatus.OVERDUE
            else -> InvoiceStatus.ISSUED
        }
        return invoice.copy(
            amountPaid = nextPaid,
            balance = nextBalance,
            status = nextStatus,
            updatedAt = nowMillis
        )
    }

    fun applyCredit(invoice: InvoiceEntity, creditAmount: Double, nowMillis: Long = System.currentTimeMillis()): InvoiceEntity {
        val nextCredit = invoice.creditAmount + creditAmount.coerceAtLeast(0.0)
        val nextNet = (invoice.grossAmount - invoice.discountAmount - nextCredit + invoice.taxAmount).coerceAtLeast(0.0)
        val nextBalance = (nextNet - invoice.amountPaid).coerceAtLeast(0.0)
        val nextStatus = when {
            invoice.status == InvoiceStatus.CANCELLED -> InvoiceStatus.CANCELLED
            nextBalance <= 0.0 -> InvoiceStatus.PAID
            invoice.amountPaid > 0.0 -> InvoiceStatus.PARTIAL
            nowMillis > invoice.dueAt -> InvoiceStatus.OVERDUE
            else -> InvoiceStatus.ISSUED
        }
        return invoice.copy(
            creditAmount = nextCredit,
            netAmount = nextNet,
            balance = nextBalance,
            status = nextStatus,
            updatedAt = nowMillis
        )
    }
}

object PaymentIntentStateMachine {
    private val allowedTransitions = mapOf(
        PaymentIntentStatus.DRAFT to setOf(PaymentIntentStatus.PENDING, PaymentIntentStatus.CANCELLED),
        PaymentIntentStatus.PENDING to setOf(PaymentIntentStatus.SUCCESSFUL, PaymentIntentStatus.FAILED, PaymentIntentStatus.EXPIRED, PaymentIntentStatus.CANCELLED),
        PaymentIntentStatus.FAILED to setOf(PaymentIntentStatus.PENDING, PaymentIntentStatus.CANCELLED),
        PaymentIntentStatus.EXPIRED to emptySet(),
        PaymentIntentStatus.CANCELLED to emptySet(),
        PaymentIntentStatus.SUCCESSFUL to emptySet()
    )

    fun canTransition(from: PaymentIntentStatus, to: PaymentIntentStatus): Boolean =
        to in allowedTransitions.getValue(from)
}

data class AccountingTransactionInput(
    val number: String,
    val draft: JournalEntryDraft,
    val debitAccount: AccountEntity,
    val creditAccount: AccountEntity,
    val subscriberId: Long? = null,
    val invoiceId: Long? = null,
    val receiptId: Long? = null,
    val paymentId: Long? = null,
    val expenseId: Long? = null,
    val creditNoteId: Long? = null,
    val createdBy: String = "SYSTEM",
    val dateMillis: Long = DateUtils.nowMillis()
)
