package com.leo.subtrackbh.core.domain.billing

import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.PaymentAllocationEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentAllocationType
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowSource
import com.leo.subtrackbh.core.data.local.entity.WindowDateStatus
import com.leo.subtrackbh.core.data.local.entity.WindowPaymentStatus
import kotlin.math.min

data class LedgerPaymentResult(
    val windows: List<SubscriptionWindowEntity>,
    val allocations: List<PaymentAllocationEntity>,
    val accountCredit: Double
)

object SubscriptionLedger {
    private const val DAY_MILLIS = 86_400_000L

    fun inclusiveEndDate(startDateMillis: Long, durationDays: Int, isMonthly: Boolean = false): Long =
        if (isMonthly) {
            DateUtils.inclusiveMonthEndDate(startDateMillis, 1)
        } else {
            DateUtils.addDays(startDateMillis, durationDays.coerceAtLeast(1) - 1)
        }

    fun nextWindowStart(existingWindows: List<SubscriptionWindowEntity>, anchorMillis: Long): Long {
        val latestEnd = existingWindows.maxOfOrNull { it.endDateMillis }
        return if (latestEnd == null) {
            DateUtils.startOfDayMillis(anchorMillis)
        } else {
            DateUtils.addDays(latestEnd, 1)
        }
    }

    fun generateMissingWindows(
        subscriberId: Long,
        existingWindows: List<SubscriptionWindowEntity>,
        planId: Long?,
        planName: String,
        planPrice: Double,
        durationDays: Int,
        anchorMillis: Long,
        isMonthly: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SubscriptionWindowEntity> {
        val windows = mutableListOf<SubscriptionWindowEntity>()
        var currentStart = nextWindowStart(existingWindows, anchorMillis)
        val today = DateUtils.startOfDayMillis(nowMillis)

        while (currentStart <= today) {
            val end = inclusiveEndDate(currentStart, durationDays, isMonthly)
            val baseAmount = if (isMonthly) planPrice else effectivePlanPrice(planPrice, durationDays)
            
            val newWindow = withCalculatedStatuses(
                SubscriptionWindowEntity(
                    subscriberId = subscriberId,
                    planId = planId,
                    planName = planName,
                    startDateMillis = currentStart,
                    endDateMillis = end,
                    durationDays = durationDays,
                    baseAmount = baseAmount,
                    source = SubscriptionWindowSource.AUTO_GENERATED,
                    sourceNotes = "Automatically generated cycle",
                    createdAt = nowMillis,
                    updatedAt = nowMillis
                ),
                nowMillis = nowMillis
            )
            windows.add(newWindow)
            currentStart = DateUtils.addDays(end, 1)
            
            // Safety break to prevent infinite loop
            if (windows.size > 100) break
        }
        return windows
    }

    private fun effectivePlanPrice(price: Double, days: Int): Double {
        return (price / 30.0) * days
    }

    fun allocatePayment(
        subscriberId: Long,
        paymentId: Long,
        amount: Double,
        discountAmount: Double = 0.0,
        existingWindows: List<SubscriptionWindowEntity>,
        planId: Long?,
        planName: String,
        planPrice: Double,
        durationDays: Int,
        requestedStartMillis: Long,
        resumeFromPaymentDate: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): LedgerPaymentResult {
        var remaining = amount.coerceAtLeast(0.0)
        val mutableWindows = existingWindows
            .sortedWith(compareBy<SubscriptionWindowEntity> { it.startDateMillis }.thenBy { it.id })
            .map { withCalculatedStatuses(it, nowMillis) }
            .toMutableList()
        val allocations = mutableListOf<PaymentAllocationEntity>()

        mutableWindows.indices.forEach { index ->
            val window = mutableWindows[index]
            val owed = window.balance.coerceAtLeast(0.0)
            if (remaining <= 0.0 || owed <= 0.0) return@forEach
            val applied = min(remaining, owed)
            remaining -= applied
            mutableWindows[index] = withCalculatedStatuses(
                window.copy(
                    amountPaid = window.amountPaid + applied,
                    balance = (window.balance - applied).coerceAtLeast(0.0),
                    updatedAt = nowMillis
                ),
                nowMillis
            )
            allocations += PaymentAllocationEntity(
                subscriberId = subscriberId,
                paymentId = paymentId,
                subscriptionWindowId = window.id.takeIf { it > 0L },
                allocationType = PaymentAllocationType.PREVIOUS_BALANCE,
                amount = applied,
                notes = "Cleared carried balance from ${humanCycle(window)}",
                createdAt = nowMillis,
                updatedAt = nowMillis
            )
        }

        val newWindowStart = if (resumeFromPaymentDate) {
            DateUtils.startOfDayMillis(requestedStartMillis)
        } else {
            nextWindowStart(mutableWindows, requestedStartMillis)
        }
        val baseAmount = planPrice.coerceAtLeast(0.0)
        // A payment may buy coverage only with funds remaining after real stored debt.
        // Never create a new unpaid window merely because a payment was recorded.
        if (remaining > 0.0) {
            val effectiveDiscount = discountAmount.coerceAtLeast(0.0).coerceAtMost(baseAmount)
            val appliedToNewWindow = min(remaining, (baseAmount - effectiveDiscount).coerceAtLeast(0.0))
            remaining -= appliedToNewWindow
            val newWindow = withCalculatedStatuses(
                SubscriptionWindowEntity(
                    subscriberId = subscriberId,
                    planId = planId,
                    planName = planName,
                    startDateMillis = newWindowStart,
                    endDateMillis = inclusiveEndDate(newWindowStart, durationDays, true),
                    durationDays = durationDays.coerceAtLeast(1),
                    baseAmount = baseAmount,
                    amountPaid = appliedToNewWindow,
                    discountAmount = effectiveDiscount,
                    balance = (baseAmount - appliedToNewWindow - effectiveDiscount).coerceAtLeast(0.0),
                    source = SubscriptionWindowSource.PAYMENT,
                    sourceNotes = "Created from payment $paymentId",
                    createdAt = nowMillis,
                    updatedAt = nowMillis
                ),
                nowMillis
            )
            mutableWindows += newWindow
            if (appliedToNewWindow > 0.0) {
                allocations += PaymentAllocationEntity(
                    subscriberId = subscriberId,
                    paymentId = paymentId,
                    subscriptionWindowId = null,
                    allocationType = PaymentAllocationType.NEW_SUBSCRIPTION,
                    amount = appliedToNewWindow,
                    notes = "Applied to ${humanCycle(newWindow)}",
                    createdAt = nowMillis,
                    updatedAt = nowMillis
                )
            }
        }

        if (remaining > 0.0) {
            allocations += PaymentAllocationEntity(
                subscriberId = subscriberId,
                paymentId = paymentId,
                subscriptionWindowId = null,
                allocationType = PaymentAllocationType.ACCOUNT_CREDIT,
                amount = remaining,
                notes = "Advance credit after subscription balances were cleared",
                createdAt = nowMillis,
                updatedAt = nowMillis
            )
        }

        return LedgerPaymentResult(
            windows = mutableWindows.sortedWith(compareBy<SubscriptionWindowEntity> { it.startDateMillis }.thenBy { it.id }),
            allocations = allocations,
            accountCredit = remaining
        )
    }

    fun createManualWindow(
        subscriberId: Long,
        existingWindows: List<SubscriptionWindowEntity>,
        planId: Long?,
        planName: String,
        planPrice: Double,
        durationDays: Int,
        requestedStartMillis: Long,
        queueAfterExisting: Boolean,
        amountPaid: Double = 0.0,
        discountAmount: Double = 0.0,
        sourceNotes: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): SubscriptionWindowEntity {
        val normalizedStart = DateUtils.startOfDayMillis(requestedStartMillis)
        val startDate = if (queueAfterExisting) {
            nextWindowStart(existingWindows, normalizedStart)
        } else {
            normalizedStart
        }
        val safeDuration = durationDays.coerceAtLeast(1)
        val isMonthly = true // Default to monthly as requested
        val baseAmount = if (isMonthly) planPrice else effectivePlanPrice(planPrice, safeDuration)
        val safeDiscount = discountAmount.coerceAtLeast(0.0).coerceAtMost(baseAmount)
        val safePaid = amountPaid.coerceAtLeast(0.0)
        return withCalculatedStatuses(
            SubscriptionWindowEntity(
                subscriberId = subscriberId,
                planId = planId,
                planName = planName,
                startDateMillis = startDate,
                endDateMillis = inclusiveEndDate(startDate, safeDuration, isMonthly),
                durationDays = safeDuration,
                baseAmount = baseAmount,
                amountPaid = safePaid,
                discountAmount = safeDiscount,
                balance = (baseAmount - safePaid - safeDiscount).coerceAtLeast(0.0),
                source = SubscriptionWindowSource.MANUAL,
                sourceNotes = sourceNotes,
                createdAt = nowMillis,
                updatedAt = nowMillis
            ),
            nowMillis = nowMillis
        )
    }

    fun applyDowntime(
        windows: List<SubscriptionWindowEntity>,
        downtimeStartMillis: Long,
        downtimeEndMillis: Long,
        includeSuspended: Boolean,
        suspendedSubscriberIds: Set<Long>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SubscriptionWindowEntity> {
        val duration = DateUtils.daysBetweenInclusive(downtimeStartMillis, downtimeEndMillis)
        if (duration <= 0) return windows

        return windows
            .groupBy { it.subscriberId }
            .flatMap { (_, subscriberWindows) ->
                var shiftDays = 0
                subscriberWindows
                    .sortedWith(compareBy<SubscriptionWindowEntity> { it.startDateMillis }.thenBy { it.id })
                    .map { original ->
                        val shifted = if (shiftDays > 0) {
                            original.copy(
                                startDateMillis = DateUtils.addDays(original.startDateMillis, shiftDays),
                                endDateMillis = DateUtils.addDays(original.endDateMillis, shiftDays),
                                updatedAt = nowMillis
                            )
                        } else {
                            original
                        }
                        val suspended = shifted.subscriberId in suspendedSubscriberIds
                        val overlapsDowntime = shifted.startDateMillis <= downtimeEndMillis &&
                            shifted.endDateMillis >= downtimeStartMillis
                        val overdueBeforeDowntime = shifted.endDateMillis < downtimeStartMillis
                        val shouldExtend = overlapsDowntime &&
                            !overdueBeforeDowntime &&
                            (includeSuspended || !suspended)
                        if (shouldExtend) {
                            shiftDays += duration
                            shifted.copy(
                                endDateMillis = DateUtils.addDays(shifted.endDateMillis, duration),
                                durationDays = shifted.durationDays + duration,
                                sourceNotes = appendNote(shifted.sourceNotes, "Extended $duration downtime day(s)."),
                                updatedAt = nowMillis
                            )
                        } else {
                            shifted
                        }
                    }
            }
            .map { withCalculatedStatuses(it, nowMillis) }
    }

    fun withCalculatedStatuses(
        window: SubscriptionWindowEntity,
        nowMillis: Long = System.currentTimeMillis(),
        suspended: Boolean = false
    ): SubscriptionWindowEntity {
        val paidValue = window.amountPaid + window.discountAmount
        val balance = (window.baseAmount - paidValue).coerceAtLeast(0.0)
        val paymentStatus = when {
            balance <= 0.0 -> WindowPaymentStatus.PAID
            paidValue > 0.0 -> WindowPaymentStatus.PARTIAL
            else -> WindowPaymentStatus.UNPAID
        }
        val today = DateUtils.startOfDayMillis(nowMillis)
        val dateStatus = when {
            suspended -> WindowDateStatus.SUSPENDED
            today < window.startDateMillis -> WindowDateStatus.QUEUED
            today <= window.endDateMillis -> WindowDateStatus.ACTIVE
            paymentStatus == WindowPaymentStatus.PAID -> WindowDateStatus.EXPIRED
            else -> WindowDateStatus.OVERDUE
        }
        return window.copy(balance = balance, paymentStatus = paymentStatus, dateStatus = dateStatus)
    }

    fun humanCycle(window: SubscriptionWindowEntity): String =
        "${DateUtils.formatReadableDate(window.startDateMillis)} - ${DateUtils.formatReadableDate(window.endDateMillis)}"

    private fun appendNote(existing: String, note: String): String =
        listOf(existing.trim(), note).filter { it.isNotBlank() }.joinToString("\n")
}
