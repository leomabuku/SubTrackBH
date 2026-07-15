package com.leo.subtrackbh.domain.accounting

import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.ExpenseEntity
import com.leo.subtrackbh.core.data.local.entity.ExpenseCategory
import com.leo.subtrackbh.core.data.local.entity.InvoiceEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentMethod
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import java.time.Instant
import java.time.ZoneId

data class DailyClosingDraft(
    val openingCash: Double,
    val cashReceived: Double,
    val mobileMoneyReceived: Double,
    val bankReceived: Double,
    val expensesPaid: Double,
    val expectedClosingBalance: Double,
    val actualClosingBalance: Double,
    val difference: Double
)

object ClosingCalculator {
    fun daily(
        openingCash: Double,
        payments: List<PaymentEntity>,
        expenses: List<ExpenseEntity>,
        actualClosingBalance: Double = openingCash + payments.sumOf { it.amount } - expenses.sumOf { it.amount }
    ): DailyClosingDraft {
        val cash = payments.filter { it.method == PaymentMethod.CASH }.sumOf { it.amount }
        val bank = payments.filter { it.method == PaymentMethod.BANK_TRANSFER }.sumOf { it.amount }
        val mobile = payments.filter { it.method !in setOf(PaymentMethod.CASH, PaymentMethod.BANK_TRANSFER) }.sumOf { it.amount }
        val expenseTotal = expenses.sumOf { it.amount }
        val expected = openingCash + cash + bank + mobile - expenseTotal
        return DailyClosingDraft(
            openingCash = openingCash,
            cashReceived = cash,
            mobileMoneyReceived = mobile,
            bankReceived = bank,
            expensesPaid = expenseTotal,
            expectedClosingBalance = expected,
            actualClosingBalance = actualClosingBalance,
            difference = actualClosingBalance - expected
        )
    }
}

data class MonthlyClosingDraft(
    val totalBilled: Double,
    val totalCollected: Double,
    val totalExpenses: Double,
    val netProfit: Double,
    val outstandingBalance: Double,
    val discountsGranted: Double,
    val downtimeCredits: Double,
    val newSubscribers: Int,
    val lostSubscribers: Int
)

object MonthlyClosingCalculator {
    fun calculate(
        invoices: List<InvoiceEntity>,
        payments: List<PaymentEntity>,
        expenses: List<ExpenseEntity>,
        subscribers: List<SubscriberEntity>,
        monthStartMillis: Long,
        monthEndMillis: Long,
        downtimeCredits: Double = 0.0
    ): MonthlyClosingDraft {
        val billed = invoices.filter { it.issuedAt in monthStartMillis..monthEndMillis }.sumOf { it.netAmount }
        val collected = payments.filter { it.paidAt in monthStartMillis..monthEndMillis && !it.isVoided }.sumOf { it.amount }
        val expenseTotal = expenses.filter { it.spentAt in monthStartMillis..monthEndMillis && !it.isVoided }.sumOf { it.amount }
        val discounts = invoices.filter { it.issuedAt in monthStartMillis..monthEndMillis }.sumOf { it.discountAmount }
        return MonthlyClosingDraft(
            totalBilled = billed,
            totalCollected = collected,
            totalExpenses = expenseTotal,
            netProfit = collected - expenseTotal,
            outstandingBalance = invoices.sumOf { it.balance },
            discountsGranted = discounts,
            downtimeCredits = downtimeCredits,
            newSubscribers = subscribers.count { it.createdAt in monthStartMillis..monthEndMillis },
            lostSubscribers = subscribers.count {
                it.updatedAt in monthStartMillis..monthEndMillis &&
                    it.status in setOf(SubscriberStatus.DISCONNECTED, SubscriberStatus.SUSPENDED)
            }
        )
    }
}

data class ReconciliationMethodLine(
    val method: PaymentMethod,
    val recordedAmount: Double,
    val actualAmount: Double,
    val difference: Double
)

object ReconciliationCalculator {
    fun lines(payments: List<PaymentEntity>, actuals: Map<PaymentMethod, Double>): List<ReconciliationMethodLine> {
        val methods = PaymentMethod.entries
        return methods.map { method ->
            val recorded = payments.filter { it.method == method && !it.isVoided }.sumOf { it.amount }
            val actual = actuals[method] ?: 0.0
            ReconciliationMethodLine(method, recorded, actual, actual - recorded)
        }
    }

    fun duplicateReferences(payments: List<PaymentEntity>): List<String> =
        payments
            .map { it.reference.trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .toList()
}

data class AgingBucketRow(
    val subscriber: SubscriberEntity,
    val totalBalance: Double,
    val current: Double,
    val days1To7: Double,
    val days8To14: Double,
    val days15To30: Double,
    val days30Plus: Double,
    val lastPaymentDate: Long?,
    val daysOverdue: Long,
    val suggestedAction: AgingSuggestedAction
)

enum class AgingSuggestedAction {
    POLITE_REMINDER,
    WARNING,
    SUSPENSION_WARNING,
    DISCONNECT_OR_SUSPEND
}

object AgingReportCalculator {
    fun calculate(
        subscribers: List<SubscriberEntity>,
        invoices: List<InvoiceEntity>,
        payments: List<PaymentEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AgingBucketRow> {
        val paymentsBySubscriber = payments.groupBy { it.subscriberId }
        return subscribers.mapNotNull { subscriber ->
            val subscriberInvoices = invoices.filter { it.subscriberId == subscriber.id && it.balance > 0.0 && !it.isVoided }
            if (subscriberInvoices.isEmpty()) return@mapNotNull null
            var current = 0.0
            var oneToSeven = 0.0
            var eightToFourteen = 0.0
            var fifteenToThirty = 0.0
            var thirtyPlus = 0.0
            subscriberInvoices.forEach { invoice ->
                val overdueDays = -DateUtils.daysUntil(invoice.dueAt, nowMillis)
                when {
                    overdueDays <= 0 -> current += invoice.balance
                    overdueDays <= 7 -> oneToSeven += invoice.balance
                    overdueDays <= 14 -> eightToFourteen += invoice.balance
                    overdueDays <= 30 -> fifteenToThirty += invoice.balance
                    else -> thirtyPlus += invoice.balance
                }
            }
            val maxOverdue = subscriberInvoices.maxOf { -DateUtils.daysUntil(it.dueAt, nowMillis) }.coerceAtLeast(0)
            AgingBucketRow(
                subscriber = subscriber,
                totalBalance = subscriberInvoices.sumOf { it.balance },
                current = current,
                days1To7 = oneToSeven,
                days8To14 = eightToFourteen,
                days15To30 = fifteenToThirty,
                days30Plus = thirtyPlus,
                lastPaymentDate = paymentsBySubscriber[subscriber.id]?.maxOfOrNull { it.paidAt },
                daysOverdue = maxOverdue,
                suggestedAction = when {
                    maxOverdue <= 0 -> AgingSuggestedAction.POLITE_REMINDER
                    maxOverdue <= 7 -> AgingSuggestedAction.WARNING
                    maxOverdue <= 14 -> AgingSuggestedAction.SUSPENSION_WARNING
                    else -> AgingSuggestedAction.DISCONNECT_OR_SUSPEND
                }
            )
        }.sortedByDescending { it.totalBalance }
    }
}

data class BusinessHealthMetrics(
    val monthlyRecurringRevenue: Double,
    val collectionRate: Double,
    val outstandingDebt: Double,
    val averageRevenuePerUser: Double,
    val profitMargin: Double,
    val starlinkCostCoverage: Double,
    val churnRate: Double,
    val newSubscribersThisMonth: Int,
    val lostSubscribersThisMonth: Int,
    val averageDaysLate: Double,
    val discountsThisMonth: Double,
    val downtimeCreditsThisMonth: Double
)

object BusinessHealthCalculator {
    fun calculate(
        invoices: List<InvoiceEntity>,
        payments: List<PaymentEntity>,
        expenses: List<ExpenseEntity>,
        subscribers: List<SubscriberEntity>,
        monthStartMillis: Long,
        monthEndMillis: Long,
        starlinkMonthlyCost: Double = expenses
            .filter { it.spentAt in monthStartMillis..monthEndMillis && it.category == ExpenseCategory.INTERNET_BILL }
            .sumOf { it.amount },
        downtimeCreditsThisMonth: Double = 0.0,
        nowMillis: Long = System.currentTimeMillis()
    ): BusinessHealthMetrics {
        val monthlyInvoices = invoices.filter { it.issuedAt in monthStartMillis..monthEndMillis && !it.isVoided }
        val monthlyPayments = payments.filter { it.paidAt in monthStartMillis..monthEndMillis && !it.isVoided }
        val monthlyExpenses = expenses.filter { it.spentAt in monthStartMillis..monthEndMillis && !it.isVoided }
        val billed = monthlyInvoices.sumOf { it.netAmount }
        val collected = monthlyPayments.sumOf { it.amount }
        val activeSubscribers = subscribers.count { it.status == SubscriberStatus.ACTIVE }.coerceAtLeast(1)
        val startingSubscribers = subscribers.count { it.createdAt < monthStartMillis }.coerceAtLeast(1)
        val lost = subscribers.count { it.updatedAt in monthStartMillis..monthEndMillis && it.status in setOf(SubscriberStatus.DISCONNECTED, SubscriberStatus.SUSPENDED) }
        val overdueInvoices = invoices.filter { it.balance > 0.0 && nowMillis > it.dueAt }
        return BusinessHealthMetrics(
            monthlyRecurringRevenue = monthlyInvoices.sumOf { it.grossAmount },
            collectionRate = percent(collected, billed),
            outstandingDebt = invoices.filter { !it.isVoided }.sumOf { it.balance },
            averageRevenuePerUser = collected / activeSubscribers,
            profitMargin = percent(collected - monthlyExpenses.sumOf { it.amount }, collected),
            starlinkCostCoverage = percent(collected, starlinkMonthlyCost),
            churnRate = percent(lost.toDouble(), startingSubscribers.toDouble()),
            newSubscribersThisMonth = subscribers.count { it.createdAt in monthStartMillis..monthEndMillis },
            lostSubscribersThisMonth = lost,
            averageDaysLate = overdueInvoices
                .map { -DateUtils.daysUntil(it.dueAt, nowMillis) }
                .takeIf { it.isNotEmpty() }
                ?.average() ?: 0.0,
            discountsThisMonth = monthlyInvoices.sumOf { it.discountAmount },
            downtimeCreditsThisMonth = downtimeCreditsThisMonth
        )
    }

    private fun percent(numerator: Double, denominator: Double): Double =
        if (denominator <= 0.0) 0.0 else numerator / denominator * 100.0
}

fun Long.monthRange(): Pair<Long, Long> {
    val date = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
    val start = date.withDayOfMonth(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val end = date.withDayOfMonth(date.lengthOfMonth()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return start to end
}
