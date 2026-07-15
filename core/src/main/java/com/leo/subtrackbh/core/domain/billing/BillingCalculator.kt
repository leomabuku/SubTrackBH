package com.leo.subtrackbh.core.domain.billing

import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

enum class PaymentState {
    PAID,
    PARTIAL,
    UNPAID,
    OVERDUE
}

data class BillingSummary(
    val amountExpected: Double,
    val amountPaid: Double,
    val amountDiscounted: Double = 0.0,
    val amountOwed: Double,
    val carriedBalance: Double,
    val paymentState: PaymentState,
    val nextDueDateMillis: Long,
    val cycleStartMillis: Long,
    val cycleEndMillis: Long,
    val cycleDays: Int,
    val subscriptionUnits: Int = 1
)

object BillingCalculator {
    private const val DAY_MILLIS = 86_400_000L

    fun calculate(
        planPrice: Double,
        cycleDays: Int,
        cycleStartMillis: Long,
        payments: List<PaymentEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        subscriptionUnits: Int = subscriptionUnits(cycleDays)
    ): BillingSummary {
        val safeDays = cycleDays.coerceAtLeast(1)
        val cycleEndMillis = cycleStartMillis + safeDays * DAY_MILLIS
        val paid = payments
            .filter { payment ->
                payment.periodStartMillis == cycleStartMillis ||
                    payment.paidAt in cycleStartMillis until cycleEndMillis
            }
            .sumOf { it.amount }
        val discounted = payments
            .filter { payment ->
                payment.periodStartMillis == cycleStartMillis ||
                    payment.paidAt in cycleStartMillis until cycleEndMillis
            }
            .sumOf { it.discountAmount }
        val expected = planPrice.coerceAtLeast(0.0)
        val owed = max(expected - paid - discounted, 0.0)

        return BillingSummary(
            amountExpected = expected,
            amountPaid = paid,
            amountDiscounted = discounted,
            amountOwed = owed,
            carriedBalance = owed,
            paymentState = stateFor(owed, paid + discounted, nowMillis, cycleEndMillis),
            nextDueDateMillis = cycleEndMillis,
            cycleStartMillis = cycleStartMillis,
            cycleEndMillis = cycleEndMillis,
            cycleDays = safeDays,
            subscriptionUnits = subscriptionUnits.coerceAtLeast(1)
        )
    }

    fun calculateAccount(
        planPrice: Double,
        cycleDays: Int,
        anchorMillis: Long,
        payments: List<PaymentEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        subscriptionUnits: Int = subscriptionUnits(cycleDays)
    ): BillingSummary {
        val safeDays = cycleDays.coerceAtLeast(1)
        val cycleMillis = safeDays * DAY_MILLIS
        val elapsedCycles = floor(((nowMillis - anchorMillis).coerceAtLeast(0L)).toDouble() / cycleMillis).toLong()
        val currentStart = anchorMillis + elapsedCycles * cycleMillis
        val currentEnd = currentStart + cycleMillis

        val expectedBeforeCurrent = elapsedCycles.coerceAtLeast(0L) * planPrice.coerceAtLeast(0.0)
        val paidBeforeCurrent = payments
            .filter { it.paidAt < currentStart }
            .sumOf { it.amount }
        val discountedBeforeCurrent = payments
            .filter { it.paidAt < currentStart }
            .sumOf { it.discountAmount }
        val carried = max(expectedBeforeCurrent - paidBeforeCurrent - discountedBeforeCurrent, 0.0)
        val currentPaid = payments
            .filter { it.paidAt in currentStart until currentEnd || it.periodStartMillis == currentStart }
            .sumOf { it.amount }
        val currentDiscounted = payments
            .filter { it.paidAt in currentStart until currentEnd || it.periodStartMillis == currentStart }
            .sumOf { it.discountAmount }
        val expected = planPrice.coerceAtLeast(0.0) + carried
        val owed = max(expected - currentPaid - currentDiscounted, 0.0)

        return BillingSummary(
            amountExpected = expected,
            amountPaid = currentPaid,
            amountDiscounted = currentDiscounted,
            amountOwed = owed,
            carriedBalance = owed,
            paymentState = stateFor(owed, currentPaid + currentDiscounted, nowMillis, currentEnd),
            nextDueDateMillis = currentEnd,
            cycleStartMillis = currentStart,
            cycleEndMillis = currentEnd,
            cycleDays = safeDays,
            subscriptionUnits = subscriptionUnits.coerceAtLeast(1)
        )
    }

    fun calculateSubscriberAccount(
        subscriber: SubscriberEntity,
        plan: PlanEntity?,
        payments: List<PaymentEntity>,
        windows: List<SubscriptionWindowEntity> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): BillingSummary {
        if (windows.isNotEmpty()) {
            return calculateFromWindows(windows, nowMillis)
        }
        val subscriptionDays = subscriber.billingDurationDays.takeIf { it > 0 }
            ?: plan?.billingDurationDays
            ?: Constants.DEFAULT_BILLING_DAYS
        val units = subscriptionUnits(subscriptionDays)
        return calculateAccount(
            planPrice = effectivePlanPrice(plan?.price ?: 0.0, subscriptionDays),
            cycleDays = effectiveCycleDays(
                subscriptionDays = subscriptionDays,
                downtimeDays = subscriber.downtimeDaysApplied,
                extraCreditDays = subscriber.extraCreditDays
            ),
            anchorMillis = subscriber.subscriptionStartDateMillis.takeIf { it > 0L }
                ?: subscriber.installDateMillis
                ?: subscriber.joinDateMillis,
            payments = payments,
            nowMillis = nowMillis,
            subscriptionUnits = units
        )
    }

    fun calculateFromWindows(
        windows: List<SubscriptionWindowEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): BillingSummary {
        val sorted = windows.sortedBy { it.startDateMillis }
        val activeOrLast = sorted.find { nowMillis in it.startDateMillis..it.endDateMillis }
            ?: sorted.findLast { it.startDateMillis <= nowMillis }
            ?: sorted.firstOrNull()

        val totalExpected = sorted.sumOf { it.baseAmount }
        val totalPaid = sorted.sumOf { it.amountPaid }
        val totalDiscounted = sorted.sumOf { it.discountAmount }
        val totalOwed = sorted.sumOf { it.balance }

        return BillingSummary(
            amountExpected = totalExpected,
            amountPaid = totalPaid,
            amountDiscounted = totalDiscounted,
            amountOwed = totalOwed,
            carriedBalance = totalOwed,
            paymentState = stateFor(
                totalOwed,
                totalPaid + totalDiscounted,
                nowMillis,
                activeOrLast?.endDateMillis ?: nowMillis
            ),
            nextDueDateMillis = activeOrLast?.endDateMillis ?: nowMillis,
            cycleStartMillis = activeOrLast?.startDateMillis ?: nowMillis,
            cycleEndMillis = activeOrLast?.endDateMillis ?: nowMillis,
            cycleDays = activeOrLast?.durationDays ?: 30,
            subscriptionUnits = 1
        )
    }

    fun subscriptionUnits(durationDays: Int): Int =
        ceil(durationDays.coerceAtLeast(1) / Constants.DEFAULT_BILLING_DAYS.toDouble()).toInt()
            .coerceAtLeast(1)

    fun effectivePlanPrice(planPrice: Double, subscriptionDays: Int): Double =
        if (subscriptionDays in 1 until Constants.DEFAULT_BILLING_DAYS) {
            planPrice.coerceAtLeast(0.0) * (subscriptionDays / Constants.DEFAULT_BILLING_DAYS.toDouble())
        } else {
            planPrice.coerceAtLeast(0.0) * subscriptionUnits(subscriptionDays)
        }

    fun effectiveCycleDays(
        subscriptionDays: Int,
        downtimeDays: Int,
        extraCreditDays: Int
    ): Int = (subscriptionDays.coerceAtLeast(1) + downtimeDays.coerceAtLeast(0) + extraCreditDays.coerceAtLeast(0))
        .coerceAtLeast(1)

    fun timelineText(summary: BillingSummary, nowMillis: Long = System.currentTimeMillis()): String {
        val remaining = DateUtils.daysUntil(summary.cycleEndMillis, nowMillis)
        val paymentOverdue = -DateUtils.daysUntil(summary.cycleStartMillis, nowMillis)
        return when {
            summary.amountOwed > 0.0 && paymentOverdue > 0 && remaining > 1 ->
                "Payment overdue $paymentOverdue days / $remaining days remaining"
            summary.amountOwed > 0.0 && paymentOverdue > 0 && remaining == 1L ->
                "Payment overdue $paymentOverdue days / 1 day remaining"
            summary.amountOwed > 0.0 && paymentOverdue > 0 && remaining == 0L ->
                "Payment overdue $paymentOverdue days / expires today"
            remaining > 1 -> "$remaining days remaining"
            remaining == 1L -> "1 day remaining"
            remaining == 0L -> "Expires today"
            remaining == -1L -> "Expired yesterday"
            else -> "Expired ${kotlin.math.abs(remaining)} days ago"
        }
    }

    private fun stateFor(
        amountOwed: Double,
        amountPaid: Double,
        nowMillis: Long,
        cycleEndMillis: Long
    ): PaymentState {
        return when {
            amountOwed <= 0.0 -> PaymentState.PAID
            amountPaid > 0.0 -> PaymentState.PARTIAL
            nowMillis > cycleEndMillis -> PaymentState.OVERDUE
            else -> PaymentState.UNPAID
        }
    }
}
