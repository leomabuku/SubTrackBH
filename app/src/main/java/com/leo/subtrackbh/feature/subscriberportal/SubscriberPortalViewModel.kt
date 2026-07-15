package com.leo.subtrackbh.feature.subscriberportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.data.local.entity.AppNotificationEntity
import com.leo.subtrackbh.core.data.local.entity.NotificationTargetRole
import com.leo.subtrackbh.core.data.local.entity.NotificationType
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.ReminderLogEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.repository.AppNotificationRepository
import com.leo.subtrackbh.core.data.repository.PaymentRepository
import com.leo.subtrackbh.core.data.repository.PlanRepository
import com.leo.subtrackbh.core.data.repository.ReminderRepository
import com.leo.subtrackbh.core.data.repository.SubscriberRepository
import com.leo.subtrackbh.domain.billing.BillingCalculator
import com.leo.subtrackbh.domain.billing.BillingSummary
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch

data class SubscriberPortalUiState(
    val subscriber: SubscriberEntity? = null,
    val planName: String = "No plan",
    val summary: BillingSummary? = null,
    val payments: List<PaymentEntity> = emptyList(),
    val reminders: List<ReminderLogEntity> = emptyList(),
    val notifications: List<AppNotificationEntity> = emptyList(),
    val message: String? = null
)

class SubscriberPortalViewModel(
    subscriberId: Long,
    subscriberRepository: SubscriberRepository,
    planRepository: PlanRepository,
    paymentRepository: PaymentRepository,
    reminderRepository: ReminderRepository,
    private val notificationRepository: AppNotificationRepository
) : ViewModel() {
    val state: StateFlow<SubscriberPortalUiState> =
        combine(
            subscriberRepository.observeSubscriber(subscriberId),
            planRepository.observeAllPlans(),
            paymentRepository.observePaymentsBySubscriber(subscriberId),
            reminderRepository.observeReminderLogsBySubscriber(subscriberId),
            notificationRepository.observeSubscriberNotifications(subscriberId)
        ) { subscriber, plans, payments, reminders, notifications ->
            val activePayments = payments.filterNot { it.isVoided }
            val plan = plans.firstOrNull { it.id == subscriber?.planId }
            SubscriberPortalUiState(
                subscriber = subscriber,
                planName = plan?.name ?: "No plan",
                summary = subscriber?.let { BillingCalculator.calculateSubscriberAccount(it, plan, activePayments) },
                payments = payments,
                reminders = reminders,
                notifications = notifications
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SubscriberPortalUiState())

    fun sendFeedback(type: NotificationType, message: String) {
        val subscriber = state.value.subscriber ?: return
        viewModelScope.launch {
            notificationRepository.insert(
                AppNotificationEntity(
                    subscriberId = subscriber.id,
                    targetRole = NotificationTargetRole.ADMIN,
                    type = type,
                    title = "Subscriber feedback: ${subscriber.fullName}",
                    message = "${subscriber.fullName} (${subscriber.roomLabel}): $message"
                )
            )
            notificationRepository.insert(
                AppNotificationEntity(
                    subscriberId = subscriber.id,
                    targetRole = NotificationTargetRole.SUBSCRIBER,
                    type = NotificationType.MESSAGE,
                    title = "Feedback sent",
                    message = "Your message was sent to admin: $message"
                )
            )
        }
    }

    class Factory(
        private val subscriberId: Long,
        private val subscriberRepository: SubscriberRepository,
        private val planRepository: PlanRepository,
        private val paymentRepository: PaymentRepository,
        private val reminderRepository: ReminderRepository,
        private val notificationRepository: AppNotificationRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SubscriberPortalViewModel(subscriberId, subscriberRepository, planRepository, paymentRepository, reminderRepository, notificationRepository) as T
    }
}
