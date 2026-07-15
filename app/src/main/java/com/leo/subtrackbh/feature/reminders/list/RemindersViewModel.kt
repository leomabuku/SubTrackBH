package com.leo.subtrackbh.feature.reminders.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.AppNotificationEntity
import com.leo.subtrackbh.core.data.local.entity.MessageTemplateEntity
import com.leo.subtrackbh.core.data.local.entity.NotificationType
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.local.entity.ReminderChannel
import com.leo.subtrackbh.core.data.local.entity.ReminderLogEntity
import com.leo.subtrackbh.core.data.local.entity.ReminderStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.data.repository.AppNotificationRepository
import com.leo.subtrackbh.core.data.repository.PaymentRepository
import com.leo.subtrackbh.core.data.repository.PlanRepository
import com.leo.subtrackbh.core.data.repository.ReminderRepository
import com.leo.subtrackbh.core.data.repository.SettingsRepository
import com.leo.subtrackbh.core.data.repository.SubscriberRepository
import com.leo.subtrackbh.core.data.repository.TemplateRepository
import com.leo.subtrackbh.domain.billing.BillingCalculator
import com.leo.subtrackbh.domain.billing.BillingSummary
import com.leo.subtrackbh.domain.billing.PaymentState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class ReminderCandidate(
    val subscriber: SubscriberEntity,
    val planName: String,
    val template: MessageTemplateEntity?,
    val summary: BillingSummary
)

data class RemindersUiState(
    val overdue: List<ReminderCandidate> = emptyList(),
    val endingSoon: List<ReminderCandidate> = emptyList(),
    val expired: List<ReminderCandidate> = emptyList(),
    val disconnected: List<ReminderCandidate> = emptyList(),
    val logs: List<ReminderLogEntity> = emptyList(),
    val groupLink: String = ""
)

private data class ReminderInputs(
    val subscribers: List<SubscriberEntity>,
    val payments: List<PaymentEntity>,
    val plans: List<PlanEntity>,
    val logs: List<ReminderLogEntity>,
    val templates: List<MessageTemplateEntity>
)

class RemindersViewModel(
    subscriberRepository: SubscriberRepository,
    paymentRepository: PaymentRepository,
    planRepository: PlanRepository,
    private val reminderRepository: ReminderRepository,
    templateRepository: TemplateRepository,
    private val settingsRepository: SettingsRepository,
    private val notificationRepository: AppNotificationRepository
) : ViewModel() {
    private val inputs: Flow<ReminderInputs> =
        combine(
            subscriberRepository.observeAllSubscribers(),
            paymentRepository.observeAllPayments(),
            planRepository.observeAllPlans(),
            reminderRepository.observeAllReminderLogs(),
            templateRepository.observeTemplates()
        ) { subscribers: List<SubscriberEntity>,
            payments: List<PaymentEntity>,
            plans: List<PlanEntity>,
            logs: List<ReminderLogEntity>,
            templates: List<MessageTemplateEntity> ->
            ReminderInputs(subscribers, payments, plans, logs, templates)
        }

    val uiState: StateFlow<RemindersUiState> =
        combine<ReminderInputs, String?, RemindersUiState>(
            inputs,
            settingsRepository.observeValue(Constants.WHATSAPP_GROUP_LINK_KEY)
        ) { inputs: ReminderInputs, groupLink: String? ->
            val planById = inputs.plans.associateBy { it.id }
            val activePayments = inputs.payments.filterNot { it.isVoided }
            val paymentTemplate = inputs.templates.firstOrNull { it.key == "PAYMENT_REMINDER" } ?: inputs.templates.firstOrNull()
            val expiringTemplate = inputs.templates.firstOrNull { it.key == "SUBSCRIPTION_EXPIRING_SOON" } ?: paymentTemplate
            val disconnectedTemplate = inputs.templates.firstOrNull { it.key == "DISCONNECTED_NOTICE" } ?: paymentTemplate
            val all = inputs.subscribers.map { subscriber ->
                val plan = planById[subscriber.planId]
                val summary = BillingCalculator.calculateSubscriberAccount(
                    subscriber = subscriber,
                    plan = plan,
                    payments = activePayments.filter { it.subscriberId == subscriber.id }
                )
                ReminderCandidate(
                    subscriber = subscriber,
                    planName = plan?.name ?: "No plan",
                    template = paymentTemplate,
                    summary = summary
                )
            }
            RemindersUiState(
                overdue = all.filter { it.summary.paymentState == PaymentState.OVERDUE }
                    .sortedByDescending { it.summary.amountOwed },
                endingSoon = all.filter { DateUtils.daysUntil(it.summary.nextDueDateMillis) in 0L..7L }
                    .map { it.copy(template = expiringTemplate) },
                expired = all.filter { DateUtils.daysUntil(it.summary.nextDueDateMillis) < 0L }
                    .sortedBy { DateUtils.daysUntil(it.summary.nextDueDateMillis) },
                disconnected = all.filter { it.subscriber.status == SubscriberStatus.DISCONNECTED }
                    .map { it.copy(template = disconnectedTemplate) },
                logs = inputs.logs,
                groupLink = groupLink.orEmpty()
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = RemindersUiState()
        )

    fun logReminder(subscriberId: Long, templateKey: String, channel: ReminderChannel, message: String) {
        viewModelScope.launch {
            reminderRepository.insert(
                ReminderLogEntity(
                    subscriberId = subscriberId,
                    templateKey = templateKey,
                    channel = channel,
                    status = ReminderStatus.SENT,
                    messagePreview = message.take(250),
                    sentAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun logGroupMessage(message: String) {
        viewModelScope.launch {
            notificationRepository.insert(
                AppNotificationEntity(
                    title = "WhatsApp group message prepared",
                    message = message.take(500),
                    type = NotificationType.MESSAGE
                )
            )
        }
    }

    class Factory(
        private val subscriberRepository: SubscriberRepository,
        private val paymentRepository: PaymentRepository,
        private val planRepository: PlanRepository,
        private val reminderRepository: ReminderRepository,
        private val templateRepository: TemplateRepository,
        private val settingsRepository: SettingsRepository,
        private val notificationRepository: AppNotificationRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            RemindersViewModel(
                subscriberRepository,
                paymentRepository,
                planRepository,
                reminderRepository,
                templateRepository,
                settingsRepository,
                notificationRepository
            ) as T
    }
}
