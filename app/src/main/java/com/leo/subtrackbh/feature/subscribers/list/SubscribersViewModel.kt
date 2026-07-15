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
import com.leo.subtrackbh.domain.billing.BillingCalculator
import com.leo.subtrackbh.domain.billing.BillingSummary
import com.leo.subtrackbh.core.domain.subscriber.SubscriberStatusPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SubscriberListRow(
    val subscriber: SubscriberEntity,
    val billingSummary: BillingSummary?
)

enum class SubscriberListFilter {
    ALL,
    ACTIVE,
    EXPIRING_SOON,
    EXPIRED,
    SUSPENDED_DISCONNECTED
}

class SubscribersViewModel(
    private val subscriberRepository: SubscriberRepository,
    paymentRepository: PaymentRepository,
    planRepository: PlanRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(SubscriberListFilter.ALL)

    val query: StateFlow<String> = searchQuery
    val filter: StateFlow<SubscriberListFilter> = selectedFilter

    val rows: StateFlow<List<SubscriberListRow>> =
        combine(
            subscriberRepository.observeAllSubscribers(),
            paymentRepository.observeAllPayments(),
            planRepository.observeAllPlans(),
            searchQuery,
            selectedFilter
        ) { subscribers, payments, plans, query, filter ->
            val planById = plans.associateBy { it.id }
            subscribers
                .filter {
                    query.isBlank() ||
                        it.fullName.contains(query, ignoreCase = true) ||
                        it.phoneNumber.contains(query, ignoreCase = true) ||
                        it.roomLabel.contains(query, ignoreCase = true)
                }
                .map { rawSubscriber ->
                    val subscriber = rawSubscriber.copy(
                        status = SubscriberStatusPolicy.resolve(rawSubscriber.status, rawSubscriber.nextDueDateMillis ?: rawSubscriber.originalExpiryDateMillis)
                    )
                    SubscriberListRow(
                        subscriber = subscriber,
                        billingSummary = BillingCalculator.calculateSubscriberAccount(
                            subscriber = subscriber,
                            plan = planById[subscriber.planId],
                            payments = payments.filter { it.subscriberId == subscriber.id }
                        )
                    )
                }
                .filter { row ->
                    val summary = row.billingSummary
                    when (filter) {
                        SubscriberListFilter.ALL -> true
                        SubscriberListFilter.ACTIVE -> row.subscriber.status == SubscriberStatus.ACTIVE
                        SubscriberListFilter.EXPIRING_SOON -> row.subscriber.status == SubscriberStatus.EXPIRING_SOON
                        SubscriberListFilter.EXPIRED -> row.subscriber.status == SubscriberStatus.EXPIRED
                        SubscriberListFilter.SUSPENDED_DISCONNECTED -> row.subscriber.status in setOf(
                            SubscriberStatus.SUSPENDED,
                            SubscriberStatus.DISCONNECTED,
                            SubscriberStatus.DISCONNECTED_MANUALLY
                        )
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
        private val planRepository: PlanRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SubscribersViewModel(subscriberRepository, paymentRepository, planRepository) as T
        }
    }
}
