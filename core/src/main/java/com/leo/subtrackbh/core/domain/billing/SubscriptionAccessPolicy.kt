package com.leo.subtrackbh.core.domain.billing

/**
 * Subscription access rules — the Kotlin twin of `web/src/lib/billing.ts`.
 *
 * The two implementations must stay in step. Both encode the product rules
 * agreed for SubTrack BH in December 2026:
 *
 *  1. One package — K150 "unlimited", billed in 30-day windows.
 *  2. A 7-day grace period runs after a window ends. The subscriber keeps
 *     internet access during grace and can still pay.
 *  3. Once grace expires the connection is cut until they resubscribe.
 *  4. On resubscription the new window is anchored to the END of the previous
 *     window, so grace days already consumed count towards the new period.
 *     Paying late shortens the new window instead of extending it.
 *
 * Access is derived from dates on read, so it is always correct without a
 * background job. Actually cutting the signal is a router-side action: the web
 * app serves /api/router/sync.rsc, which the MikroTik polls (see
 * docs/mikrotik/).
 *
 * If you change a rule here, change it in billing.ts and in
 * SubscriptionAccessPolicyTest.kt together.
 */
object SubscriptionAccessPolicy {
    const val GRACE_DAYS: Int = 7
    const val DAY_MILLIS: Long = 86_400_000L
    const val DEFAULT_CYCLE_DAYS: Int = 30

    /** Where a subscriber stands right now. */
    enum class Access {
        /** Window still running — full access. */
        ACTIVE,

        /** Window ended, grace period running — access kept, payment late. */
        GRACE,

        /** Grace expired (or the window was expired by hand) — access cut. */
        SUSPENDED,

        /** No window at all. */
        NONE
    }

    data class AccessInfo(
        val state: Access,
        val windowEndMillis: Long?,
        val graceEndMillis: Long?,
        /** Whole days left in grace; 0 once suspended. */
        val graceDaysLeft: Int,
        val label: String,
        val hint: String
    )

    /**
     * Derives access from the newest window. Pass null when the subscriber has
     * never had a window.
     *
     * [expiredByStatus] mirrors the web `window.status === 'EXPIRED'` check:
     * an admin can expire a window by hand and that must cut access even if
     * the dates still look valid.
     */
    fun access(
        windowEndMillis: Long?,
        windowStartMillis: Long? = null,
        expiredByStatus: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): AccessInfo {
        if (windowEndMillis == null) {
            return AccessInfo(
                state = Access.NONE,
                windowEndMillis = null,
                graceEndMillis = null,
                graceDaysLeft = 0,
                label = "Not subscribed",
                hint = "No subscription window — contact the office to start one."
            )
        }

        val graceEnd = windowEndMillis + GRACE_DAYS * DAY_MILLIS

        if (expiredByStatus || nowMillis >= graceEnd) {
            return AccessInfo(
                state = Access.SUSPENDED,
                windowEndMillis = windowEndMillis,
                graceEndMillis = graceEnd,
                graceDaysLeft = 0,
                label = "Suspended",
                hint = "Grace ended ${shortDate(graceEnd)}. Internet access is cut until the subscriber resubscribes."
            )
        }

        if (nowMillis >= windowEndMillis) {
            val daysLeft = maxOf(1, ceilDays(graceEnd - nowMillis))
            return AccessInfo(
                state = Access.GRACE,
                windowEndMillis = windowEndMillis,
                graceEndMillis = graceEnd,
                graceDaysLeft = daysLeft,
                label = "Grace period",
                hint = "Window ended ${shortDate(windowEndMillis)}. Pay within $daysLeft day" +
                    (if (daysLeft == 1) "" else "s") + " or access is cut on ${shortDate(graceEnd)}."
            )
        }

        val daysToEnd = ceilDays(windowEndMillis - nowMillis)
        return AccessInfo(
            state = Access.ACTIVE,
            windowEndMillis = windowEndMillis,
            graceEndMillis = graceEnd,
            graceDaysLeft = 0,
            label = "Active",
            hint = "Valid until ${shortDate(windowEndMillis)} · $daysToEnd day" +
                (if (daysToEnd == 1) "" else "s") + " remaining."
        )
    }

    /** True when the router should keep this subscriber online. */
    fun allowsInternet(info: AccessInfo): Boolean = info.state == Access.ACTIVE || info.state == Access.GRACE

    /**
     * Anchors the next window to the END of the previous one, so grace days
     * already used count towards the new period. If the previous window ended
     * so long ago that the whole anchored period has elapsed, a fresh window
     * starts from now instead of handing out time that has already passed.
     */
    fun nextWindowStart(
        previousEndMillis: Long?,
        cycleDays: Int = DEFAULT_CYCLE_DAYS,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val cycle = (if (cycleDays > 0) cycleDays else DEFAULT_CYCLE_DAYS) * DAY_MILLIS
        if (previousEndMillis == null) return nowMillis
        if (previousEndMillis + cycle <= nowMillis) return nowMillis
        return previousEndMillis
    }

    /** Adds one billing cycle to a start date and returns both endpoints. */
    fun windowPeriod(
        startMillis: Long,
        cycleDays: Int = DEFAULT_CYCLE_DAYS
    ): Pair<Long, Long> {
        val cycle = (if (cycleDays > 0) cycleDays else DEFAULT_CYCLE_DAYS) * DAY_MILLIS
        return startMillis to (startMillis + cycle)
    }

    /**
     * The resubscription the web app's admin "Renew" button performs: anchor,
     * guard against a window that has already elapsed, and report the endpoints.
     */
    fun renewalPlan(
        previousEndMillis: Long?,
        cycleDays: Int = DEFAULT_CYCLE_DAYS,
        nowMillis: Long = System.currentTimeMillis()
    ): RenewalPlan {
        val startsAt = nextWindowStart(previousEndMillis, cycleDays, nowMillis)
        val endsAt = windowPeriod(startsAt, cycleDays).second
        return RenewalPlan(startsAt, endsAt, alreadyElapsed = endsAt <= nowMillis)
    }

    data class RenewalPlan(
        val startsAtMillis: Long,
        val endsAtMillis: Long,
        /** True when the anchored window would already have expired. */
        val alreadyElapsed: Boolean
    )

    private fun ceilDays(millis: Long): Int =
        (((millis + DAY_MILLIS - 1) / DAY_MILLIS).coerceAtLeast(1L)).toInt()

    private fun shortDate(millis: Long): String {
        val fmt = java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.UK)
        return fmt.format(java.util.Date(millis))
    }
}