package com.leo.subtrackbh.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.ExpenseEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.local.entity.ReminderLogEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity
import com.leo.subtrackbh.core.data.local.entity.WindowDateStatus
import com.leo.subtrackbh.core.data.local.entity.WindowPaymentStatus
import com.leo.subtrackbh.core.data.repository.DashboardRepository
import com.leo.subtrackbh.data.sync.SyncRepository
import com.leo.subtrackbh.data.sync.SyncResult
import com.leo.subtrackbh.core.domain.subscriber.SubscriberStatusPolicy
import com.leo.subtrackbh.core.domain.subscriber.BillingStatus
import com.leo.subtrackbh.core.domain.subscriber.SubscriberAccountState
import com.leo.subtrackbh.core.domain.subscriber.SubscriberAccountStatePolicy
import com.leo.subtrackbh.core.data.local.entity.ServiceAccessStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriberLifecycleStatus
import com.leo.subtrackbh.core.util.DayBoundaryTicker
import com.leo.subtrackbh.core.data.repository.SettingsRepository
import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.domain.billing.BillingCalculator
import com.leo.subtrackbh.domain.billing.BillingSummary
import com.leo.subtrackbh.domain.billing.PaymentState
import com.leo.subtrackbh.domain.billing.SubscriptionLedger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

data class DashboardUiState(
    val totalSubscribers: Int = 0,
    val activeSubscribers: Int = 0,
    val overdueSubscribers: Int = 0,
    val partialSubscribers: Int = 0,
    val disconnectedSubscribers: Int = 0,
    val expiringToday: Int = 0,
    val expiringWithinThreeDays: Int = 0,
    val expiredSubscribers: Int = 0,
    val suspendedSubscribers: Int = 0,
    val collectedToday: Double = 0.0,
    val collectedThisMonth: Double = 0.0,
    val expectedMonthlyRevenue: Double = 0.0,
    val averagePaymentThisMonth: Double = 0.0,
    val paymentsThisMonth: Int = 0,
    val pendingManualDisconnections: Int = 0,
    val pendingManualReconnections: Int = 0,
    val totalRevenue: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val netIncome: Double = 0.0,
    val totalOutstanding: Double = 0.0,
    val activePlans: Int = 0,
    val pendingReminders: Int = 0,
    val activeWindows: Int = 0,
    val queuedWindows: Int = 0,
    val overdueWindows: Int = 0,
    val paidWindows: Int = 0,
    val partialWindows: Int = 0,
    val unpaidWindows: Int = 0,
    val expiringSoonRows: List<SubscriberBillingRow> = emptyList(),
    val isSyncing: Boolean = false,
    val syncErrorMessage: String? = null,
    val lastSuccessfulSyncAt: Long? = null,
    val pendingUploads: Int = 0,
    val failedSyncCount: Int = 0,
    val recentPayments: List<PaymentEntity> = emptyList(),
    val revenueByMethod: List<Pair<String, Double>> = emptyList(),
    val subscriptionWindowRows: List<DashboardWindowRow> = emptyList(),
    val prioritySubscribers: List<SubscriberBillingRow> = emptyList()
)

data class SubscriberBillingRow(
    val subscriber: SubscriberEntity,
    val planName: String,
    val amountOwed: Double,
    val paymentState: PaymentState,
    val nextDueDateMillis: Long,
    val summary: BillingSummary,
    val accountState: SubscriberAccountState
)

data class DashboardWindowRow(
    val subscriberName: String,
    val roomLabel: String,
    val window: SubscriptionWindowEntity
)

private data class DashboardDataSnapshot(
    val payments: List<PaymentEntity>,
    val plans: List<PlanEntity>,
    val reminders: List<ReminderLogEntity>,
    val expenses: List<ExpenseEntity>,
    val windows: List<SubscriptionWindowEntity>,
    val now: Long,
    val expiringSoonDays: Int
)

class DashboardViewModel(
    dashboardRepository: DashboardRepository,
    private val syncRepository: SyncRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val _isSyncing = MutableStateFlow(false)
    private val _syncStatus = MutableStateFlow(SyncResult())

    init {
        viewModelScope.launch { _syncStatus.value = syncRepository.currentStatus() }
    }

    private val dataSnapshot =
        combine(
            dashboardRepository.observePayments(),
            dashboardRepository.observePlans(),
            dashboardRepository.observeReminderLogs(),
            dashboardRepository.observeExpenses(),
            combine(dashboardRepository.observeSubscriptionWindows(), DayBoundaryTicker.flow(), settingsRepository.observeValue(Constants.EXPIRING_SOON_DAYS_KEY)) { windows, now, warning -> Triple(windows, now, warning) }
        ) { payments, plans, reminders, expenses, timedWindows ->
            DashboardDataSnapshot(
                payments = payments,
                plans = plans,
                reminders = reminders,
                expenses = expenses,
                windows = timedWindows.first,
                now = timedWindows.second,
                expiringSoonDays = timedWindows.third?.toIntOrNull()?.coerceIn(0, 30) ?: 3
            )
        }

    val uiState: StateFlow<DashboardUiState> =
        combine(
            dashboardRepository.observeSubscribers(),
            dataSnapshot,
            _isSyncing,
            _syncStatus
        ) { subscribers, snapshot, isSyncing, syncStatus ->
            val payments = snapshot.payments.filterNot { it.isVoided }
            val plans = snapshot.plans
            val reminders = snapshot.reminders
            val expenses = snapshot.expenses.filterNot { it.isVoided }
            val windows = snapshot.windows.filter { !it.isVoided && it.deletedAt == null }
            val now = snapshot.now
            val planById = plans.associateBy { it.id }
            val visibleSubscribers = subscribers.filter { it.deletedAt == null }
            val rows = visibleSubscribers.map { subscriber ->
                val plan = planById[subscriber.planId]
                val subscriberWindows = windows.filter { it.subscriberId == subscriber.id }
                val summary = BillingCalculator.calculateSubscriberAccount(
                    subscriber = subscriber,
                    plan = plan,
                    payments = payments.filter { it.subscriberId == subscriber.id },
                    windows = subscriberWindows,
                    nowMillis = now
                )
                SubscriberBillingRow(
                    subscriber = subscriber,
                    planName = plan?.name ?: "No plan",
                    amountOwed = summary.amountOwed,
                    paymentState = summary.paymentState,
                    nextDueDateMillis = summary.nextDueDateMillis,
                    summary = summary,
                    accountState = SubscriberAccountStatePolicy.resolve(subscriber, subscriberWindows, now, snapshot.expiringSoonDays)
                )
            }

            val priority = rows
                .filter { it.amountOwed > 0.0 || it.accountState.billingStatus == BillingStatus.OVERDUE || it.accountState.accessStatus == ServiceAccessStatus.BLOCKED }
                .sortedByDescending { it.amountOwed }
                .take(6)
            val windowsWithStatus = windows.map { SubscriptionLedger.withCalculatedStatuses(it) }
            val subscriberById = visibleSubscribers.associateBy { it.id }
            val windowRows = windowsWithStatus
                .sortedWith(compareBy<SubscriptionWindowEntity> { it.startDateMillis }.thenBy { it.id })
                .map { window ->
                    val subscriber = subscriberById[window.subscriberId]
                    DashboardWindowRow(
                        subscriberName = subscriber?.fullName ?: "Unknown subscriber",
                        roomLabel = subscriber?.roomLabel ?: "",
                        window = window
                    )
                }
            val expiringSoon = rows
                .filter { DateUtils.daysUntil(it.nextDueDateMillis) in 0L..3L }
                .sortedBy { it.nextDueDateMillis }
                .take(8)

            val zone = ZoneId.systemDefault()
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            val todayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
            val tomorrowStart = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val monthStart = today.withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val nextMonthStart = today.plusMonths(1).withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val paymentsThisMonth = payments.filter { it.paidAt in monthStart until nextMonthStart }

            DashboardUiState(
                totalSubscribers = rows.count { it.accountState.lifecycleStatus == SubscriberLifecycleStatus.CURRENT },
                activeSubscribers = rows.count { it.accountState.lifecycleStatus == SubscriberLifecycleStatus.CURRENT && it.accountState.billingStatus in setOf(BillingStatus.ACTIVE, BillingStatus.EXPIRING_SOON) },
                overdueSubscribers = rows.count { it.accountState.billingStatus == BillingStatus.OVERDUE || it.accountState.hasOverdueBalanceDuringCoverage },
                partialSubscribers = rows.count { it.paymentState == PaymentState.PARTIAL },
                disconnectedSubscribers = rows.count { it.accountState.accessStatus == ServiceAccessStatus.BLOCKED },
                expiringToday = rows.count { DateUtils.daysUntil(it.nextDueDateMillis) == 0L },
                expiringWithinThreeDays = expiringSoon.size,
                expiredSubscribers = rows.count { it.accountState.billingStatus == BillingStatus.EXPIRED },
                suspendedSubscribers = rows.count { it.accountState.accessStatus == ServiceAccessStatus.BLOCKED && it.subscriber.accessPausesBilling },
                collectedToday = payments.filter { it.paidAt in todayStart until tomorrowStart }.sumOf { it.amount },
                collectedThisMonth = paymentsThisMonth.sumOf { it.amount },
                expectedMonthlyRevenue = rows.filter { it.accountState.lifecycleStatus == SubscriberLifecycleStatus.CURRENT && it.accountState.billingStatus in setOf(BillingStatus.ACTIVE, BillingStatus.EXPIRING_SOON) }.sumOf { planById[it.subscriber.planId]?.price ?: 0.0 },
                averagePaymentThisMonth = paymentsThisMonth.map { it.amount }.average().takeUnless { it.isNaN() } ?: 0.0,
                paymentsThisMonth = paymentsThisMonth.size,
                pendingManualDisconnections = rows.count { it.accountState.billingStatus in setOf(BillingStatus.EXPIRED, BillingStatus.OVERDUE) && it.accountState.accessStatus == ServiceAccessStatus.CONNECTED },
                pendingManualReconnections = rows.count { it.accountState.accessStatus == ServiceAccessStatus.BLOCKED && it.amountOwed <= 0.0 },
                totalRevenue = payments.sumOf { it.amount },
                totalExpenses = expenses.sumOf { it.amount },
                netIncome = payments.sumOf { it.amount } - expenses.sumOf { it.amount },
                totalOutstanding = rows.sumOf { it.amountOwed },
                activePlans = plans.count { it.isActive },
                pendingReminders = reminders.count { it.sentAt == null },
                activeWindows = windowsWithStatus.count { it.dateStatus == WindowDateStatus.ACTIVE },
                queuedWindows = windowsWithStatus.count { it.dateStatus == WindowDateStatus.QUEUED },
                overdueWindows = windowsWithStatus.count { it.dateStatus == WindowDateStatus.OVERDUE },
                paidWindows = windowsWithStatus.count { it.paymentStatus == WindowPaymentStatus.PAID },
                partialWindows = windowsWithStatus.count { it.paymentStatus == WindowPaymentStatus.PARTIAL },
                unpaidWindows = windowsWithStatus.count { it.paymentStatus == WindowPaymentStatus.UNPAID },
                expiringSoonRows = expiringSoon,
                isSyncing = isSyncing,
                syncErrorMessage = syncStatus.errorMessage,
                lastSuccessfulSyncAt = syncStatus.lastSuccessfulSyncAt,
                pendingUploads = syncStatus.pendingUploads,
                failedSyncCount = syncStatus.failedCount,
                recentPayments = payments.sortedByDescending { it.paidAt }.take(5),
                revenueByMethod = payments
                    .groupBy { it.method.name.lowercase().replace('_', ' ').replaceFirstChar { char -> char.uppercase() } }
                    .map { (method, methodPayments) -> method to methodPayments.sumOf { it.amount } }
                    .sortedByDescending { it.second },
                subscriptionWindowRows = windowRows,
                prioritySubscribers = priority
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DashboardUiState()
        )

    fun syncNow() {
        viewModelScope.launch {
            _isSyncing.value = true
            val result = syncRepository.syncNow()
            _syncStatus.value = result
            _isSyncing.value = false
        }
    }

    class Factory(
        private val dashboardRepository: DashboardRepository,
        private val syncRepository: SyncRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(dashboardRepository, syncRepository, settingsRepository) as T
        }
    }
}
