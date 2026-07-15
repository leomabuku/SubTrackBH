package com.leo.subtrackbh

import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity
import com.leo.subtrackbh.core.data.local.entity.WindowDateStatus
import com.leo.subtrackbh.core.data.local.entity.WindowPaymentStatus
import com.leo.subtrackbh.domain.billing.SubscriptionLedger
import org.junit.Assert.assertEquals
import org.junit.Test

class ManualSubscriptionWindowTest {
    @Test
    fun `manual subscription queues after latest existing window by default`() {
        val existing = listOf(
            SubscriptionWindowEntity(
                id = 1,
                subscriberId = 7,
                planName = "Monthly",
                startDateMillis = day(2026, 4, 8),
                endDateMillis = day(2026, 5, 7),
                durationDays = 30,
                baseAmount = 100.0,
                amountPaid = 100.0,
                balance = 0.0,
                paymentStatus = WindowPaymentStatus.PAID,
                dateStatus = WindowDateStatus.ACTIVE
            )
        )

        val window = SubscriptionLedger.createManualWindow(
            subscriberId = 7,
            existingWindows = existing,
            planId = 2,
            planName = "Monthly",
            planPrice = 100.0,
            durationDays = 30,
            requestedStartMillis = day(2026, 5, 1),
            queueAfterExisting = true,
            amountPaid = 0.0,
            discountAmount = 0.0,
            nowMillis = day(2026, 5, 1)
        )

        assertEquals(day(2026, 5, 8), window.startDateMillis)
        assertEquals(day(2026, 6, 6), window.endDateMillis)
        assertEquals(WindowDateStatus.QUEUED, window.dateStatus)
        assertEquals(WindowPaymentStatus.UNPAID, window.paymentStatus)
        assertEquals(100.0, window.balance, 0.001)
    }

    @Test
    fun `manual subscription can preserve exact backdated start when not queued`() {
        val existing = listOf(
            SubscriptionWindowEntity(
                id = 1,
                subscriberId = 7,
                planName = "Monthly",
                startDateMillis = day(2026, 4, 8),
                endDateMillis = day(2026, 5, 7),
                durationDays = 30,
                baseAmount = 100.0
            )
        )

        val window = SubscriptionLedger.createManualWindow(
            subscriberId = 7,
            existingWindows = existing,
            planId = 2,
            planName = "Monthly",
            planPrice = 100.0,
            durationDays = 15,
            requestedStartMillis = day(2026, 3, 1),
            queueAfterExisting = false,
            amountPaid = 50.0,
            discountAmount = 0.0,
            nowMillis = day(2026, 5, 1)
        )

        assertEquals(day(2026, 3, 1), window.startDateMillis)
        assertEquals(day(2026, 3, 15), window.endDateMillis)
        assertEquals(WindowPaymentStatus.PAID, window.paymentStatus)
        assertEquals(0.0, window.balance, 0.001)
    }

    private fun day(year: Int, month: Int, day: Int): Long =
        java.time.LocalDate.of(year, month, day)
            .atStartOfDay(java.time.ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
}
