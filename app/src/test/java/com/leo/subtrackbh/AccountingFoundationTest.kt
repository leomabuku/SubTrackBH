package com.leo.subtrackbh

import com.leo.subtrackbh.core.data.local.entity.*
import com.leo.subtrackbh.domain.accounting.AccountCodes
import com.leo.subtrackbh.domain.accounting.AccountingRules
import com.leo.subtrackbh.domain.accounting.AgingReportCalculator
import com.leo.subtrackbh.domain.accounting.AgingSuggestedAction
import com.leo.subtrackbh.domain.accounting.BusinessHealthCalculator
import com.leo.subtrackbh.domain.accounting.ClosingCalculator
import com.leo.subtrackbh.domain.accounting.DocumentNumberFormatter
import com.leo.subtrackbh.domain.accounting.InvoiceStatusCalculator
import com.leo.subtrackbh.domain.accounting.MonthlyClosingCalculator
import com.leo.subtrackbh.domain.accounting.PaymentIntentStateMachine
import com.leo.subtrackbh.domain.accounting.ReconciliationCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountingFoundationTest {
    @Test
    fun numberingFormatsByTypeYearAndSequence() {
        assertEquals("INV-2026-000001", DocumentNumberFormatter.format(DocumentNumberType.INV, 2026, 1))
        assertEquals("RCT-2026-000125", DocumentNumberFormatter.format(DocumentNumberType.RCT, 2026, 125))
    }

    @Test
    fun accountingRulesCreateExpectedJournalSides() {
        val invoice = AccountingRules.invoice("INV-2026-000001", 100.0)
        assertEquals(AccountingTransactionType.INVOICE, invoice.transactionType)
        assertEquals(AccountCodes.ACCOUNTS_RECEIVABLE, invoice.debitAccountCode)
        assertEquals(AccountCodes.SUBSCRIPTION_REVENUE, invoice.creditAccountCode)

        val payment = AccountingRules.payment("RCT-2026-000001", PaymentMethod.MTN_MONEY, 100.0)
        assertEquals(AccountCodes.MOBILE_MONEY, payment.debitAccountCode)
        assertEquals(AccountCodes.ACCOUNTS_RECEIVABLE, payment.creditAccountCode)

        val downtime = AccountingRules.creditNote("CRN-2026-000001", CreditNoteSource.DOWNTIME, 25.0)
        assertEquals(AccountCodes.DOWNTIME_CREDITS, downtime.debitAccountCode)
        assertEquals(AccountCodes.ACCOUNTS_RECEIVABLE, downtime.creditAccountCode)
    }

    @Test
    fun invoiceStatusUpdatesWhenPaymentsAndCreditsAreApplied() {
        val invoice = InvoiceEntity(
            invoiceNumber = "INV-2026-000001",
            subscriberId = 1L,
            billingPeriodStart = 1_700_000_000_000L,
            billingPeriodEnd = 1_702_000_000_000L,
            grossAmount = 100.0,
            netAmount = 100.0,
            balance = 100.0,
            dueAt = 1_702_000_000_000L
        )

        val partial = InvoiceStatusCalculator.applyPayment(invoice, 40.0)
        assertEquals(InvoiceStatus.PARTIAL, partial.status)
        assertEquals(60.0, partial.balance, 0.0)

        val paid = InvoiceStatusCalculator.applyCredit(partial, 60.0)
        assertEquals(InvoiceStatus.PAID, paid.status)
        assertEquals(0.0, paid.balance, 0.0)
    }

    @Test
    fun dailyClosingSummarizesPaymentMethodsAndDifference() {
        val payments = listOf(
            payment(50.0, PaymentMethod.CASH),
            payment(100.0, PaymentMethod.AIRTEL_MONEY),
            payment(25.0, PaymentMethod.BANK_TRANSFER)
        )
        val expenses = listOf(expense(30.0))

        val closing = ClosingCalculator.daily(
            openingCash = 10.0,
            payments = payments,
            expenses = expenses,
            actualClosingBalance = 150.0
        )

        assertEquals(50.0, closing.cashReceived, 0.0)
        assertEquals(100.0, closing.mobileMoneyReceived, 0.0)
        assertEquals(25.0, closing.bankReceived, 0.0)
        assertEquals(155.0, closing.expectedClosingBalance, 0.0)
        assertEquals(-5.0, closing.difference, 0.0)
    }

    @Test
    fun reconciliationFindsDifferencesAndDuplicateReferences() {
        val payments = listOf(
            payment(50.0, PaymentMethod.CASH, reference = "ABC"),
            payment(40.0, PaymentMethod.CASH, reference = "ABC")
        )
        val lines = ReconciliationCalculator.lines(payments, mapOf(PaymentMethod.CASH to 100.0))

        assertEquals(10.0, lines.first { it.method == PaymentMethod.CASH }.difference, 0.0)
        assertEquals(listOf("ABC"), ReconciliationCalculator.duplicateReferences(payments))
    }

    @Test
    fun agingReportBucketsBalancesAndActions() {
        val now = 1_800_000_000_000L
        val subscriber = SubscriberEntity(id = 1L, fullName = "Alex", phoneNumber = "", roomLabel = "Jupiter")
        val invoices = listOf(
            invoice(balance = 20.0, dueAt = now + 86_400_000L),
            invoice(balance = 80.0, dueAt = now - 16L * 86_400_000L)
        )

        val row = AgingReportCalculator.calculate(listOf(subscriber), invoices, emptyList(), now).single()

        assertEquals(20.0, row.current, 0.0)
        assertEquals(80.0, row.days15To30, 0.0)
        assertEquals(AgingSuggestedAction.DISCONNECT_OR_SUSPEND, row.suggestedAction)
    }

    @Test
    fun businessHealthCalculatesCoreMetrics() {
        val start = 1_800_000_000_000L
        val end = start + 30L * 86_400_000L
        val metrics = BusinessHealthCalculator.calculate(
            invoices = listOf(invoice(balance = 25.0, netAmount = 100.0, issuedAt = start, discount = 10.0)),
            payments = listOf(payment(80.0, PaymentMethod.CASH, paidAt = start)),
            expenses = listOf(expense(20.0, spentAt = start, category = ExpenseCategory.INTERNET_BILL)),
            subscribers = listOf(
                SubscriberEntity(fullName = "One", phoneNumber = "", roomLabel = "A", status = SubscriberStatus.ACTIVE, createdAt = start),
                SubscriberEntity(fullName = "Two", phoneNumber = "", roomLabel = "B", status = SubscriberStatus.DISCONNECTED, createdAt = start - 1, updatedAt = start)
            ),
            monthStartMillis = start,
            monthEndMillis = end
        )

        assertEquals(80.0, metrics.collectionRate, 0.0)
        assertEquals(75.0, metrics.profitMargin, 0.0)
        assertEquals(400.0, metrics.starlinkCostCoverage, 0.0)
        assertEquals(10.0, metrics.discountsThisMonth, 0.0)
    }

    @Test
    fun monthlyClosingSummarizesBusinessPeriod() {
        val start = 1_800_000_000_000L
        val end = start + 30L * 86_400_000L
        val draft = MonthlyClosingCalculator.calculate(
            invoices = listOf(invoice(balance = 25.0, netAmount = 100.0, issuedAt = start)),
            payments = listOf(payment(75.0, PaymentMethod.CASH, paidAt = start)),
            expenses = listOf(expense(20.0, spentAt = start)),
            subscribers = listOf(SubscriberEntity(fullName = "New", phoneNumber = "", roomLabel = "A", createdAt = start)),
            monthStartMillis = start,
            monthEndMillis = end
        )

        assertEquals(100.0, draft.totalBilled, 0.0)
        assertEquals(75.0, draft.totalCollected, 0.0)
        assertEquals(55.0, draft.netProfit, 0.0)
        assertEquals(1, draft.newSubscribers)
    }

    @Test
    fun paymentIntentTransitionsAreConstrained() {
        assertTrue(PaymentIntentStateMachine.canTransition(PaymentIntentStatus.DRAFT, PaymentIntentStatus.PENDING))
        assertTrue(PaymentIntentStateMachine.canTransition(PaymentIntentStatus.PENDING, PaymentIntentStatus.SUCCESSFUL))
        assertFalse(PaymentIntentStateMachine.canTransition(PaymentIntentStatus.SUCCESSFUL, PaymentIntentStatus.FAILED))
    }

    private fun payment(
        amount: Double,
        method: PaymentMethod,
        paidAt: Long = 1_800_000_000_000L,
        reference: String = ""
    ) = PaymentEntity(
        subscriberId = 1L,
        amount = amount,
        method = method,
        reference = reference,
        paidAt = paidAt,
        periodLabel = "Test"
    )

    private fun expense(
        amount: Double,
        spentAt: Long = 1_800_000_000_000L,
        category: ExpenseCategory = ExpenseCategory.OTHER
    ) = ExpenseEntity(
        title = "Expense",
        amount = amount,
        category = category,
        spentAt = spentAt
    )

    private fun invoice(
        balance: Double,
        netAmount: Double = balance,
        issuedAt: Long = 1_800_000_000_000L,
        dueAt: Long = 1_800_000_000_000L,
        discount: Double = 0.0
    ) = InvoiceEntity(
        invoiceNumber = "INV-${balance.toInt()}",
        subscriberId = 1L,
        billingPeriodStart = issuedAt,
        billingPeriodEnd = dueAt,
        grossAmount = netAmount + discount,
        discountAmount = discount,
        netAmount = netAmount,
        balance = balance,
        issuedAt = issuedAt,
        dueAt = dueAt
    )
}
