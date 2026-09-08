package com.leo.subtrackbh.core.domain.subscriber

import com.leo.subtrackbh.core.data.local.entity.ServiceAccessStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberLifecycleStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity
import com.leo.subtrackbh.core.data.local.entity.WindowPaymentStatus
import com.leo.subtrackbh.core.util.DateUtils

enum class BillingStatus {
    NO_SUBSCRIPTION,
    UPCOMING,
    ACTIVE,
    EXPIRING_SOON,
    EXPIRED,
    OVERDUE
}

/** Canonical, display-ready account state shared by the admin and subscriber apps. */
data class SubscriberAccountState(
    val lifecycleStatus: SubscriberLifecycleStatus,
    val accessStatus: ServiceAccessStatus,
    val billingStatus: BillingStatus,
    val paymentStatus: WindowPaymentStatus,
    val currentWindow: SubscriptionWindowEntity?,
    val daysRemaining: Long?,
    val currentBalance: Double,
    val overdueBalance: Double,
    val accountBalance: Double,
    val paidThroughMillis: Long?,
    val hasOverdueBalanceDuringCoverage: Boolean
)

object SubscriberAccountStatePolicy {
    fun resolve(
        subscriber: SubscriberEntity,
        windows: List<SubscriptionWindowEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        expiringSoonDays: Int = 3
    ): SubscriberAccountState {
        val today = DateUtils.startOfDayMillis(nowMillis)
        val activeWindows = windows
            .asSequence()
            .filter { !it.isVoided && it.deletedAt == null }
            .sortedWith(compareBy<SubscriptionWindowEntity> { it.startDateMillis }.thenBy { it.id })
            .toList()
        val current = activeWindows.lastOrNull { today in it.startDateMillis..it.endDateMillis }
        val past = activeWindows.filter { it.endDateMillis < today }
        val future = activeWindows.filter { it.startDateMillis > today }
        val overdueBalance = past.sumOf { it.balance.coerceAtLeast(0.0) }
        val accountBalance = activeWindows.sumOf { it.balance.coerceAtLeast(0.0) }
        val daysRemaining = current?.let { DateUtils.daysUntil(it.endDateMillis, nowMillis) }
        val billingStatus = when {
            current != null && (daysRemaining ?: Long.MAX_VALUE) <= expiringSoonDays.coerceAtLeast(0) ->
                BillingStatus.EXPIRING_SOON
            current != null -> BillingStatus.ACTIVE
            overdueBalance > 0.005 -> BillingStatus.OVERDUE
            future.isNotEmpty() -> BillingStatus.UPCOMING
            past.isNotEmpty() -> BillingStatus.EXPIRED
            else -> BillingStatus.NO_SUBSCRIPTION
        }
        val paymentStatus = current?.paymentStatus
            ?: past.lastOrNull()?.paymentStatus
            ?: future.firstOrNull()?.paymentStatus
            ?: WindowPaymentStatus.UNPAID

        return SubscriberAccountState(
            lifecycleStatus = subscriber.lifecycleStatus,
            accessStatus = subscriber.accessStatus,
            billingStatus = billingStatus,
            paymentStatus = paymentStatus,
            currentWindow = current,
            daysRemaining = daysRemaining,
            currentBalance = current?.balance?.coerceAtLeast(0.0) ?: 0.0,
            overdueBalance = overdueBalance,
            accountBalance = accountBalance,
            paidThroughMillis = activeWindows.maxOfOrNull { it.endDateMillis },
            hasOverdueBalanceDuringCoverage = current != null && overdueBalance > 0.005
        )
    }
}
