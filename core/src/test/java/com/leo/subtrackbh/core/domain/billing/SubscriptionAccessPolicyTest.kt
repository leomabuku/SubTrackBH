package com.leo.subtrackbh.core.domain.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Mirrors the acceptance tests run against `web/src/lib/billing.ts`.
 * If a web rule changes, this file must change with it.
 */
class SubscriptionAccessPolicyTest {

    private val day = SubscriptionAccessPolicy.DAY_MILLIS
    private val cycle = 30 * day

    // 2026-01-01T00:00:00Z
    private val t0 = 1_767_225_600_000L

    private fun access(end: Long?, now: Long, expired: Boolean = false) =
        SubscriptionAccessPolicy.access(windowEndMillis = end, nowMillis = now, expiredByStatus = expired)

    @Test
    fun noWindow_isNone_andCutsInternet() {
        val info = access(null, t0)
        assertEquals(SubscriptionAccessPolicy.Access.NONE, info.state)
        assertFalse(SubscriptionAccessPolicy.allowsInternet(info))
    }

    @Test
    fun midWindow_isActive_andKeepsInternet() {
        val end = t0 + cycle
        val info = access(end, t0 + 10 * day)
        assertEquals(SubscriptionAccessPolicy.Access.ACTIVE, info.state)
        assertTrue(SubscriptionAccessPolicy.allowsInternet(info))
        assertEquals(end + SubscriptionAccessPolicy.GRACE_DAYS * day, info.graceEndMillis)
    }

    @Test
    fun exactlyAtWindowEnd_isAlreadyGrace() {
        val end = t0 + cycle
        val info = access(end, end)
        assertEquals(SubscriptionAccessPolicy.Access.GRACE, info.state)
        assertTrue(SubscriptionAccessPolicy.allowsInternet(info))
    }

    @Test
    fun oneMillisecondBeforeWindowEnd_isActive() {
        val end = t0 + cycle
        assertEquals(SubscriptionAccessPolicy.Access.ACTIVE, access(end, end - 1).state)
    }

    @Test
    fun graceCountsSevenWholeDays() {
        val end = t0 + cycle
        val graceEnd = end + 7 * day
        assertEquals(SubscriptionAccessPolicy.Access.GRACE, access(end, graceEnd - 1).state)
        assertEquals(SubscriptionAccessPolicy.Access.SUSPENDED, access(end, graceEnd).state)
    }

    @Test
    fun graceDaysLeftCountsDownAndNeverReturnsZeroWhileInGrace() {
        val end = t0 + cycle
        assertEquals(7, access(end, end + 1).graceDaysLeft)
        assertEquals(1, access(end, end + 6 * day + 1).graceDaysLeft)
        assertEquals(0, access(end, end + 7 * day).graceDaysLeft)
    }

    @Test
    fun expiredWindowStatusCutsAccessEvenWhenDatesLookValid() {
        val end = t0 + cycle
        val info = access(end, t0 + day, expired = true)
        assertEquals(SubscriptionAccessPolicy.Access.SUSPENDED, info.state)
        assertFalse(SubscriptionAccessPolicy.allowsInternet(info))
    }

    @Test
    fun resubscriptionAnchorsToPreviousWindowEnd() {
        // Window 1-30 Jan, grace 31 Jan - 6 Feb, subscriber pays on 4 Feb.
        val previousEnd = t0 + cycle
        val paidAt = previousEnd + 4 * day
        val plan = SubscriptionAccessPolicy.renewalPlan(previousEnd, 30, paidAt)

        // New window starts where the old one ended, not where payment landed.
        assertEquals(previousEnd, plan.startsAtMillis)
        assertEquals(previousEnd + cycle, plan.endsAtMillis)
        assertFalse(plan.alreadyElapsed)
    }

    @Test
    fun latePaymentShortensTheNewWindowInsteadOfExtendingIt() {
        val previousEnd = t0 + cycle
        val paidAt = previousEnd + 4 * day
        val plan = SubscriptionAccessPolicy.renewalPlan(previousEnd, 30, paidAt)

        // 26 days of the new 30-day window are already consumed by the 4 grace days.
        val remainingDays = (plan.endsAtMillis - paidAt) / day
        assertEquals(26L, remainingDays)
    }

    @Test
    fun paymentLongAfterExpiryStartsAFreshWindow() {
        val previousEnd = t0 + cycle
        val paidAt = previousEnd + 45 * day // more than a full cycle late
        val plan = SubscriptionAccessPolicy.renewalPlan(previousEnd, 30, paidAt)

        assertEquals(paidAt, plan.startsAtMillis)
        assertEquals(paidAt + cycle, plan.endsAtMillis)
        assertFalse(plan.alreadyElapsed)
    }

    @Test
    fun staleAnchorFallsBackToNowInsteadOfHandingOutElapsedTime() {
        val previousEnd = t0 + cycle
        val now = previousEnd + cycle + day
        val plan = SubscriptionAccessPolicy.renewalPlan(previousEnd, 30, now)
        // A whole cycle late: the anchored window would already be over, so the
        // new window starts from now rather than from the stale anchor.
        assertEquals(now, plan.startsAtMillis)
        assertFalse(plan.alreadyElapsed)
    }

    @Test
    fun firstSubscriptionStartsFromNow() {
        val now = t0 + 5 * day
        val plan = SubscriptionAccessPolicy.renewalPlan(null, 30, now)
        assertEquals(now, plan.startsAtMillis)
        assertEquals(now + cycle, plan.endsAtMillis)
    }

    @Test
    fun windowPeriodAddsOneCycle() {
        val (start, end) = SubscriptionAccessPolicy.windowPeriod(t0, 30)
        assertEquals(t0, start)
        assertEquals(t0 + cycle, end)
    }

    @Test
    fun zeroOrNegativeCycleFallsBackToThirtyDays() {
        val plan = SubscriptionAccessPolicy.renewalPlan(null, 0, t0)
        assertEquals(t0 + cycle, plan.endsAtMillis)
    }

    @Test
    fun graceConstantMatchesTheWebPolicy() {
        assertEquals(7, SubscriptionAccessPolicy.GRACE_DAYS)
        assertEquals(30, SubscriptionAccessPolicy.DEFAULT_CYCLE_DAYS)
    }
}