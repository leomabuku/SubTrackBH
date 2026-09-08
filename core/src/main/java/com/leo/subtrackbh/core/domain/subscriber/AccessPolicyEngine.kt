package com.leo.subtrackbh.core.domain.subscriber

import com.leo.subtrackbh.core.data.local.entity.ServicePolicyState
import com.leo.subtrackbh.core.data.local.entity.SubscriberLifecycleStatus
import com.leo.subtrackbh.core.data.local.entity.WindowPaymentStatus
import com.leo.subtrackbh.core.util.DateUtils

enum class PartialPaymentActivationPolicy {
    FULL_RENEWAL_REQUIRED_FOR_AUTO_ACTIVATION,
    ADMIN_OVERRIDE_ALLOWED
}

data class AccessPolicyDecision(
    val state: ServicePolicyState,
    val graceEndsAtMillis: Long?,
    val graceDaysRemaining: Int?,
    val routerAction: RouterAction?,
    val reason: String
)

enum class RouterAction { BLOCK, RESTORE }

/** Pure policy: billing decides intent, while a RouterGateway executes it separately. */
object AccessPolicyEngine {
    private const val DAY = 86_400_000L

    fun evaluate(
        lifecycle: SubscriberLifecycleStatus,
        coverageEndMillis: Long?,
        paymentStatus: WindowPaymentStatus,
        currentState: ServicePolicyState,
        nowMillis: Long = System.currentTimeMillis(),
        gracePeriodDays: Int = 7,
        partialPolicy: PartialPaymentActivationPolicy = PartialPaymentActivationPolicy.FULL_RENEWAL_REQUIRED_FOR_AUTO_ACTIVATION,
        partialOverride: Boolean = false
    ): AccessPolicyDecision {
        if (lifecycle == SubscriberLifecycleStatus.TERMINATED) {
            val alreadyBlocked = currentState == ServicePolicyState.BLOCKED
            return AccessPolicyDecision(
                if (alreadyBlocked) ServicePolicyState.BLOCKED else ServicePolicyState.BLOCK_PENDING,
                null,
                null,
                RouterAction.BLOCK.takeUnless { alreadyBlocked },
                "Subscriber lifecycle is terminated"
            )
        }
        val today = DateUtils.startOfDayMillis(nowMillis)
        val coverageEnd = coverageEndMillis?.let(DateUtils::startOfDayMillis)
            ?: return if (currentState == ServicePolicyState.BLOCKED) {
                AccessPolicyDecision(ServicePolicyState.BLOCKED, null, null, null, "No valid subscription coverage")
            } else {
                AccessPolicyDecision(ServicePolicyState.BLOCK_PENDING, null, null, RouterAction.BLOCK, "No valid subscription coverage")
            }
        val qualifyingPayment = paymentStatus == WindowPaymentStatus.PAID ||
            (paymentStatus == WindowPaymentStatus.PARTIAL && partialPolicy == PartialPaymentActivationPolicy.ADMIN_OVERRIDE_ALLOWED && partialOverride)
        if (coverageEnd >= today) {
            val needsRestore = qualifyingPayment && currentState == ServicePolicyState.BLOCKED
            val retainedState = if (currentState == ServicePolicyState.BLOCKED && !qualifyingPayment) ServicePolicyState.BLOCKED else ServicePolicyState.ACTIVE
            return AccessPolicyDecision(
                state = if (needsRestore) ServicePolicyState.RESTORE_PENDING else retainedState,
                graceEndsAtMillis = null,
                graceDaysRemaining = null,
                routerAction = RouterAction.RESTORE.takeIf { needsRestore },
                reason = when {
                    needsRestore -> "Qualifying coverage is available; restore service"
                    retainedState == ServicePolicyState.BLOCKED -> "Blocked service requires full renewal or an authorized partial-payment override"
                    else -> "Subscription coverage is active"
                }
            )
        }
        val graceDays = gracePeriodDays.coerceIn(0, 30)
        val graceEnd = coverageEnd + graceDays * DAY
        if (today <= graceEnd) {
            val remaining = ((graceEnd - today) / DAY).toInt().coerceAtLeast(0)
            return AccessPolicyDecision(ServicePolicyState.GRACE_PERIOD, graceEnd, remaining, null, "Coverage expired; service remains available during grace")
        }
        return AccessPolicyDecision(
            state = if (currentState == ServicePolicyState.BLOCKED) ServicePolicyState.BLOCKED else ServicePolicyState.BLOCK_PENDING,
            graceEndsAtMillis = graceEnd,
            graceDaysRemaining = 0,
            routerAction = RouterAction.BLOCK.takeIf { currentState != ServicePolicyState.BLOCKED },
            reason = "Grace period ended without a qualifying renewal"
        )
    }

    fun renewalStart(
        previousCoverageEndMillis: Long,
        paidAtMillis: Long,
        wasBlocked: Boolean
    ): Long = if (wasBlocked) DateUtils.startOfDayMillis(paidAtMillis) else DateUtils.startOfDayMillis(previousCoverageEndMillis) + DAY
}
