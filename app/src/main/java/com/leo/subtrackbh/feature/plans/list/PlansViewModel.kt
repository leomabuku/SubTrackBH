package com.leo.subtrackbh.feature.plans.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.repository.PlanRepository
import com.leo.subtrackbh.core.data.repository.SubscriberRepository
import com.leo.subtrackbh.core.data.local.entity.SubscriberLifecycleStatus
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

data class PlanListRow(val plan: PlanEntity, val currentSubscriberCount: Int)

class PlansViewModel(
    private val planRepository: PlanRepository,
    subscriberRepository: SubscriberRepository
) : ViewModel() {

    val plans: StateFlow<List<PlanListRow>> =
        combine(planRepository.observeAllPlans(), subscriberRepository.observeAllSubscribers()) { plans, subscribers ->
            plans.map { plan ->
                PlanListRow(plan, subscribers.count { it.planId == plan.id && it.lifecycleStatus == SubscriberLifecycleStatus.CURRENT && !it.isBillingLocked })
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    class Factory(
        private val planRepository: PlanRepository,
        private val subscriberRepository: SubscriberRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlansViewModel(planRepository, subscriberRepository) as T
        }
    }
}
