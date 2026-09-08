package com.leo.subtrackbh.feature.subscribers.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.repository.PaymentRepository
import com.leo.subtrackbh.core.data.repository.PlanRepository
import com.leo.subtrackbh.core.data.repository.SubscriberRepository
import com.leo.subtrackbh.core.data.repository.SubscriptionLedgerRepository
import com.leo.subtrackbh.domain.billing.BillingCalculator
import com.leo.subtrackbh.domain.billing.BillingSummary
import com.leo.subtrackbh.core.domain.subscriber.BillingStatus
import com.leo.subtrackbh.core.domain.subscriber.SubscriberAccountState
import com.leo.subtrackbh.core.domain.subscriber.SubscriberAccountStatePolicy
import com.leo.subtrackbh.core.data.local.entity.ServiceAccessStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriberLifecycleStatus
import com.leo.subtrackbh.core.util.DayBoundaryTicker
import com.leo.subtrackbh.core.data.repository.SettingsRepository
import com.leo.subtrackbh.core.util.Constants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SubscriberListRow(
    val subscriber: SubscriberEntity,
    val billingSummary: BillingSummary?,
    val accountState: SubscriberAccountState
)

enum class SubscriberListFilter {
    ALL,
    CURRENT,
    EXPIRING,
    OVERDUE,
    BLOCKED,
    TERMINATED
}

class SubscribersViewModel(
    private val subscriberRepository: SubscriberRepository,
    paymentRepository: PaymentRepository,
    planRepository: PlanRepository,
    ledgerRepository: SubscriptionLedgerRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(SubscriberListFilter.ALL)

    val query: StateFlow<String> = searchQuery
    val filter: StateFlow<SubscriberListFilter> = selectedFilter

    val rows: StateFlow<List<SubscriberListRow>> =
        combine(
            subscriberRepository.observeAllSubscribers(),
            paymentRepository.observeAllPayments(),
            combine(planRepository.observeAllPlans(), ledgerRepository.observeAllWindows(), DayBoundaryTicker.flow(), settingsRepository.observeValue(Constants.EXPIRING_SOON_DAYS_KEY)) { plans, windows, now, warning -> listOf(plans, windows, now, warning) },
            searchQuery,
            selectedFilter
        ) { subscribers, payments, planWindowsNow, query, filter ->
            @Suppress("UNCHECKED_CAST") val plans = planWindowsNow[0] as List<com.leo.subtrackbh.core.data.local.entity.PlanEntity>
            @Suppress("UNCHECKED_CAST") val windows = planWindowsNow[1] as List<com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity>
            val now = planWindowsNow[2] as Long
            val warningDays = (planWindowsNow[3] as String?)?.toIntOrNull()?.coerceIn(0, 30) ?: 3
            val planById = plans.associateBy { it.id }
            subscribers
                .filter {
                    query.isBlank() ||
                        it.fullName.contains(query, ignoreCase = true) ||
                        it.phoneNumber.contains(query, ignoreCase = true) ||
                        it.roomLabel.contains(query, ignoreCase = true)
                }
                .map { subscriber ->
                    val subscriberWindows = windows.filter { it.subscriberId == subscriber.id }
                    SubscriberListRow(
                        subscriber = subscriber,
                        billingSummary = BillingCalculator.calculateSubscriberAccount(
                            subscriber = subscriber,
                            plan = planById[subscriber.planId],
                            payments = payments.filter { it.subscriberId == subscriber.id && !it.isVoided },
                            windows = subscriberWindows,
                            nowMillis = now
                        ),
                        accountState = SubscriberAccountStatePolicy.resolve(subscriber, subscriberWindows, now, warningDays)
                    )
                }
                .filter { row ->
                    when (filter) {
                        SubscriberListFilter.ALL -> true
                        SubscriberListFilter.CURRENT -> row.accountState.lifecycleStatus == SubscriberLifecycleStatus.CURRENT
                        SubscriberListFilter.EXPIRING -> row.accountState.billingStatus == BillingStatus.EXPIRING_SOON
                        SubscriberListFilter.OVERDUE -> row.accountState.billingStatus == BillingStatus.OVERDUE || row.accountState.hasOverdueBalanceDuringCoverage
                        SubscriberListFilter.BLOCKED -> row.accountState.accessStatus in setOf(ServiceAccessStatus.BLOCKED, ServiceAccessStatus.BLOCK_PENDING, ServiceAccessStatus.RESTORE_PENDING)
                        SubscriberListFilter.TERMINATED -> row.accountState.lifecycleStatus == SubscriberLifecycleStatus.TERMINATED
                    }
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun onSearchQueryChange(value: String) {
        searchQuery.value = value
    }

    fun onFilterChange(value: SubscriberListFilter) {
        selectedFilter.value = value
    }

    class Factory(
        private val subscriberRepository: SubscriberRepository,
        private val paymentRepository: PaymentRepository,
        private val planRepository: PlanRepository,
        private val ledgerRepository: SubscriptionLedgerRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SubscribersViewModel(subscriberRepository, paymentRepository, planRepository, ledgerRepository, settingsRepository) as T
        }
    }
}
