package com.leo.subtrackbh.core.domain.subscriber

import com.leo.subtrackbh.core.data.local.entity.ServiceAccessStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberLifecycleStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity
import com.leo.subtrackbh.core.data.local.entity.WindowPaymentStatus
import com.leo.subtrackbh.core.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriberAccountStatePolicyTest {
    private val now = 1_750_000_000_000L
    private val today = DateUtils.startOfDayMillis(now)

    @Test
    fun noCoverage_isNoSubscriptionAndUnpaid() {
        val state = resolve()

        assertEquals(BillingStatus.NO_SUBSCRIPTION, state.billingStatus)
        assertEquals(WindowPaymentStatus.UNPAID, state.paymentStatus)
        assertNull(state.currentWindow)
    }

    @Test
    fun currentPaidCoverage_isActivePaid() {
        val state = resolve(window(-5, 10, 0.0, WindowPaymentStatus.PAID))

        assertEquals(BillingStatus.ACTIVE, state.billingStatus)
        assertEquals(WindowPaymentStatus.PAID, state.paymentStatus)
        assertEquals(0.0, state.currentBalance, 0.001)
    }

    @Test
    fun warningThreshold_isConfigurableAndInclusive() {
        val coverage = window(-10, 4, 25.0, WindowPaymentStatus.PARTIAL)

        assertEquals(BillingStatus.ACTIVE, resolve(coverage, warningDays = 3).billingStatus)
        assertEquals(BillingStatus.EXPIRING_SOON, resolve(coverage, warningDays = 4).billingStatus)
    }

    @Test
    fun pastOutstandingCoverage_isOverdue() {
        val state = resolve(window(-30, -1, 100.0, WindowPaymentStatus.UNPAID))

        assertEquals(BillingStatus.OVERDUE, state.billingStatus)
        assertEquals(100.0, state.overdueBalance, 0.001)
    }

    @Test
    fun fullySettledPastCoverage_isExpired() {
        val state = resolve(window(-30, -1, 0.0, WindowPaymentStatus.PAID))

        assertEquals(BillingStatus.EXPIRED, state.billingStatus)
        assertEquals(WindowPaymentStatus.PAID, state.paymentStatus)
    }

    @Test
    fun futureCoverage_isUpcoming() {
        val state = resolve(window(1, 30, 100.0, WindowPaymentStatus.UNPAID))

        assertEquals(BillingStatus.UPCOMING, state.billingStatus)
    }

    @Test
    fun activeCoverageWithOlderDebt_staysActiveAndShowsSeparateWarning() {
        val oldDebt = window(-35, -6, 50.0, WindowPaymentStatus.PARTIAL)
        val current = window(-5, 20, 0.0, WindowPaymentStatus.PAID)
        val state = resolve(oldDebt, current)

        assertEquals(BillingStatus.ACTIVE, state.billingStatus)
        assertTrue(state.hasOverdueBalanceDuringCoverage)
        assertEquals(50.0, state.overdueBalance, 0.001)
    }

    @Test
    fun voidedAndDeletedWindows_doNotAffectNormalState() {
        val voided = window(-30, -1, 100.0, WindowPaymentStatus.UNPAID).copy(isVoided = true)
        val deleted = window(-30, -1, 100.0, WindowPaymentStatus.UNPAID).copy(deletedAt = now)
        val state = resolve(voided, deleted)

        assertEquals(BillingStatus.NO_SUBSCRIPTION, state.billingStatus)
        assertEquals(0.0, state.accountBalance, 0.001)
    }

    @Test
    fun dayBoundary_recalculatesActiveCoverageAsExpired() {
        val endsToday = window(-29, 0, 0.0, WindowPaymentStatus.PAID)
        val beforeMidnight = SubscriberAccountStatePolicy.resolve(subscriber(), listOf(endsToday), today)
        val nextDay = SubscriberAccountStatePolicy.resolve(subscriber(), listOf(endsToday), DateUtils.addDays(today, 1))

        assertEquals(BillingStatus.EXPIRING_SOON, beforeMidnight.billingStatus)
        assertEquals(BillingStatus.EXPIRED, nextDay.billingStatus)
    }

    @Test
    fun lifecycleAndAccess_areIndependentFromBilling() {
        val subscriber = subscriber().copy(
            lifecycleStatus = SubscriberLifecycleStatus.TERMINATED,
            accessStatus = ServiceAccessStatus.BLOCKED
        )
        val state = SubscriberAccountStatePolicy.resolve(subscriber, listOf(window(-2, 10, 0.0, WindowPaymentStatus.PAID)), now)

        assertEquals(BillingStatus.ACTIVE, state.billingStatus)
        assertEquals(SubscriberLifecycleStatus.TERMINATED, state.lifecycleStatus)
        assertEquals(ServiceAccessStatus.BLOCKED, state.accessStatus)
        assertFalse(state.hasOverdueBalanceDuringCoverage)
    }

    private fun resolve(vararg windows: SubscriptionWindowEntity, warningDays: Int = 3) =
        SubscriberAccountStatePolicy.resolve(subscriber(), windows.toList(), now, warningDays)

    private fun subscriber() = SubscriberEntity(
        id = 1,
        fullName = "Test Subscriber",
        phoneNumber = "0970000000",
        roomLabel = "Room 1"
    )

    private fun window(
        startOffsetDays: Int,
        endOffsetDays: Int,
        balance: Double,
        paymentStatus: WindowPaymentStatus
    ) = SubscriptionWindowEntity(
        subscriberId = 1,
        planName = "Monthly",
        startDateMillis = DateUtils.addDays(today, startOffsetDays),
        endDateMillis = DateUtils.addDays(today, endOffsetDays),
        durationDays = endOffsetDays - startOffsetDays + 1,
        baseAmount = 100.0,
        amountPaid = (100.0 - balance).coerceAtLeast(0.0),
        balance = balance,
        paymentStatus = paymentStatus
    )
}
