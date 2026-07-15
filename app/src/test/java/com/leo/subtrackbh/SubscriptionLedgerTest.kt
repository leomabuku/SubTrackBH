package com.leo.subtrackbh

import com.leo.subtrackbh.core.data.local.entity.PaymentAllocationEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentAllocationType
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity
import com.leo.subtrackbh.core.data.local.entity.WindowDateStatus
import com.leo.subtrackbh.core.data.local.entity.WindowPaymentStatus
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.domain.billing.SubscriptionLedger
import org.junit.Assert.assertEquals
import org.junit.Test

class SubscriptionLedgerTest {
    private val day = 86_400_000L

    @Test
    fun thirtyDayWindowStartingAprilEightEndsMaySevenAndQueuesNextDay() {
        val aprilEight = DateUtils.startOfDayMillis(1_744_067_200_000L)

        assertEquals(DateUtils.addDays(aprilEight, 29), SubscriptionLedger.inclusiveEndDate(aprilEight, 30))
        assertEquals(aprilEight, SubscriptionLedger.nextWindowStart(emptyList(), aprilEight))
    }

    @Test
    fun newSubscriptionQueuesAfterExistingActiveWindow() {
        val start = DateUtils.startOfDayMillis(1_744_067_200_000L)
        val current = window(
            start = start,
            durationDays = 30,
            baseAmount = 100.0,
            amountPaid = 100.0
        )

        val nextStart = SubscriptionLedger.nextWindowStart(listOf(current), start + 23 * day)

        assertEquals(current.endDateMillis + day, nextStart)
    }

    @Test
    fun paymentClearsOldBalanceBeforeNewWindow() {
        val start = DateUtils.startOfDayMillis(1_744_067_200_000L)
        val oldWindow = window(
            id = 1,
            start = start,
            durationDays = 30,
            baseAmount = 100.0,
            amountPaid = 60.0
        )

        val result = SubscriptionLedger.allocatePayment(
            subscriberId = 7,
            paymentId = 99,
            amount = 100.0,
            existingWindows = listOf(oldWindow),
            planId = 3,
            planName = "Monthly",
            planPrice = 100.0,
            durationDays = 30,
            requestedStartMillis = start + 23 * day,
            nowMillis = start + 23 * day
        )

        assertEquals(2, result.windows.size)
        assertEquals(100.0, result.windows.first { it.id == 1L }.amountPaid, 0.0)
        assertEquals(0.0, result.windows.first { it.id == 1L }.balance, 0.0)
        assertEquals(WindowPaymentStatus.PAID, result.windows.first { it.id == 1L }.paymentStatus)

        val newWindow = result.windows.first { it.id == 0L }
        assertEquals(60.0, newWindow.amountPaid, 0.0)
        assertEquals(40.0, newWindow.balance, 0.0)
        assertEquals(WindowPaymentStatus.PARTIAL, newWindow.paymentStatus)
        assertEquals(oldWindow.endDateMillis + day, newWindow.startDateMillis)

        assertEquals(
            listOf(PaymentAllocationType.PREVIOUS_BALANCE, PaymentAllocationType.NEW_SUBSCRIPTION),
            result.allocations.map(PaymentAllocationEntity::allocationType)
        )
    }

    @Test
    fun globalDowntimeOnlyExtendsWindowsActiveDuringDowntime() {
        val start = DateUtils.startOfDayMillis(1_744_067_200_000L)
        val activeWindow = window(id = 1, start = start, durationDays = 30, baseAmount = 100.0)
        val overdueWindow = window(id = 2, start = start - 60 * day, durationDays = 30, baseAmount = 100.0)
        val queuedWindow = window(id = 3, start = start + 40 * day, durationDays = 30, baseAmount = 100.0)

        val adjusted = SubscriptionLedger.applyDowntime(
            windows = listOf(activeWindow, overdueWindow, queuedWindow),
            downtimeStartMillis = start + 2 * day,
            downtimeEndMillis = start + 4 * day,
            includeSuspended = false,
            suspendedSubscriberIds = emptySet()
        )

        assertEquals(activeWindow.endDateMillis + 3 * day, adjusted.first { it.id == 1L }.endDateMillis)
        assertEquals(overdueWindow.endDateMillis, adjusted.first { it.id == 2L }.endDateMillis)
        assertEquals(queuedWindow.endDateMillis + 3 * day, adjusted.first { it.id == 3L }.endDateMillis)
    }

    @Test
    fun dateAndPaymentStatusesAreSeparate() {
        val start = DateUtils.startOfDayMillis(1_744_067_200_000L)
        val activePartial = window(
            start = start,
            durationDays = 30,
            baseAmount = 100.0,
            amountPaid = 60.0
        )

        val calculated = SubscriptionLedger.withCalculatedStatuses(activePartial, nowMillis = start + 10 * day)

        assertEquals(WindowDateStatus.ACTIVE, calculated.dateStatus)
        assertEquals(WindowPaymentStatus.PARTIAL, calculated.paymentStatus)
    }

    private fun window(
        id: Long = 0,
        start: Long,
        durationDays: Int,
        baseAmount: Double,
        amountPaid: Double = 0.0
    ): SubscriptionWindowEntity =
        SubscriptionWindowEntity(
            id = id,
            subscriberId = 1,
            planId = 1,
            planName = "Monthly",
            startDateMillis = start,
            endDateMillis = SubscriptionLedger.inclusiveEndDate(start, durationDays),
            durationDays = durationDays,
            baseAmount = baseAmount,
            amountPaid = amountPaid,
            balance = (baseAmount - amountPaid).coerceAtLeast(0.0)
        )
}
