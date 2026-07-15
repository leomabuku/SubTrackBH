package com.leo.subtrackbh.core.domain.billing

import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaidCoverageAllocationTest {
    private val oldWindow = SubscriptionWindowEntity(
        id = 10,
        subscriberId = 1,
        planName = "Monthly",
        startDateMillis = 1_700_000_000_000,
        endDateMillis = 1_702_505_600_000,
        durationDays = 30,
        baseAmount = 100.0,
        balance = 100.0
    )

    @Test fun paymentThatOnlyClearsDebtDoesNotCreateAnotherWindow() {
        val result = SubscriptionLedger.allocatePayment(
            subscriberId = 1,
            paymentId = 20,
            amount = 100.0,
            existingWindows = listOf(oldWindow),
            planId = 1,
            planName = "Monthly",
            planPrice = 100.0,
            durationDays = 30,
            requestedStartMillis = 1_710_000_000_000
        )

        assertEquals(1, result.windows.size)
        assertEquals(0.0, result.windows.single().balance, 0.0)
        assertTrue(result.windows.none { it.source == SubscriptionWindowSource.PAYMENT })
    }

    @Test fun disconnectedRenewalStartsOnPaymentDateAfterDebtIsCleared() {
        val paymentDate = 1_710_000_000_000
        val result = SubscriptionLedger.allocatePayment(
            subscriberId = 1,
            paymentId = 21,
            amount = 200.0,
            existingWindows = listOf(oldWindow),
            planId = 1,
            planName = "Monthly",
            planPrice = 100.0,
            durationDays = 30,
            requestedStartMillis = paymentDate,
            resumeFromPaymentDate = true
        )

        val purchased = result.windows.single { it.source == SubscriptionWindowSource.PAYMENT }
        assertEquals(com.leo.subtrackbh.core.util.DateUtils.startOfDayMillis(paymentDate), purchased.startDateMillis)
        assertEquals(0.0, purchased.balance, 0.0)
    }
}
