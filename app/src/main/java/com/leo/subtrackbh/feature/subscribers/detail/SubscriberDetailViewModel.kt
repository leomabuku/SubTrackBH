package com.leo.subtrackbh.feature.subscribers.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.DeviceRecordEntity
import com.leo.subtrackbh.core.data.local.entity.DeviceStatus
import com.leo.subtrackbh.core.data.local.entity.DeviceType
import com.leo.subtrackbh.core.data.local.entity.MessageTemplateEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.ReminderChannel
import com.leo.subtrackbh.core.data.local.entity.ReminderLogEntity
import com.leo.subtrackbh.core.data.local.entity.ReminderStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriberContactEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentAllocationEntity
import com.leo.subtrackbh.core.data.repository.DeviceRepository
import com.leo.subtrackbh.core.data.repository.PaymentRepository
import com.leo.subtrackbh.core.data.repository.PlanRepository
import com.leo.subtrackbh.core.data.repository.ReminderRepository
import com.leo.subtrackbh.core.data.repository.SubscriberContactRepository
import com.leo.subtrackbh.core.data.repository.SubscriberRepository
import com.leo.subtrackbh.core.data.repository.SubscriptionLedgerRepository
import com.leo.subtrackbh.core.data.repository.TemplateRepository
import com.leo.subtrackbh.domain.billing.BillingCalculator
import com.leo.subtrackbh.domain.billing.BillingSummary
import com.leo.subtrackbh.domain.billing.SubscriptionLedger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SubscriberDetailUiState(
    val subscriber: SubscriberEntity? = null,
    val planName: String = "No plan",
    val planPrice: Double = 0.0,
    val billingSummary: BillingSummary? = null,
    val subscriptionWindows: List<SubscriptionWindowEntity> = emptyList(),
    val paymentAllocations: List<PaymentAllocationEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val contacts: List<SubscriberContactEntity> = emptyList(),
    val devices: List<DeviceRecordEntity> = emptyList(),
    val reminders: List<ReminderLogEntity> = emptyList(),
    val templates: List<MessageTemplateEntity> = emptyList(),
    val downtimeStartMillis: Long = DateUtils.todayStartMillis(),
    val downtimeEndMillis: Long = DateUtils.todayStartMillis(),
    val message: String? = null
)

class SubscriberDetailViewModel(
    private val subscriberId: Long,
    private val subscriberRepository: SubscriberRepository,
    planRepository: PlanRepository,
    paymentRepository: PaymentRepository,
    ledgerRepository: SubscriptionLedgerRepository,
    private val deviceRepository: DeviceRepository,
    private val reminderRepository: ReminderRepository,
    private val contactRepository: SubscriberContactRepository,
    templateRepository: TemplateRepository
) : ViewModel() {

    private val notice = MutableStateFlow<String?>(null)
    private val downtimeStart = MutableStateFlow(DateUtils.todayStartMillis())
    private val downtimeEnd = MutableStateFlow(DateUtils.todayStartMillis())

    init {
        viewModelScope.launch {
            val subscriber = subscriberRepository.getSubscriberById(subscriberId)
            if (subscriber != null) {
                val plan = subscriber.planId?.let { planRepository.getById(it) }
                ledgerRepository.ensureCyclesUpToDate(subscriber, plan)
            }
        }
    }

    private data class AccountSnapshot(
        val subscriber: SubscriberEntity?,
        val planName: String,
        val planPrice: Double,
        val billingSummary: BillingSummary?,
        val subscriptionWindows: List<SubscriptionWindowEntity>,
        val paymentAllocations: List<PaymentAllocationEntity>,
        val payments: List<PaymentEntity>
    )

    private data class ActivitySnapshot(
        val devices: List<DeviceRecordEntity>,
        val contacts: List<SubscriberContactEntity>,
        val reminders: List<ReminderLogEntity>,
        val templates: List<MessageTemplateEntity>,
        val message: String?
    )

    private val accountSnapshot: Flow<AccountSnapshot> =
        combine(
            subscriberRepository.observeSubscriber(subscriberId),
            planRepository.observeAllPlans(),
            paymentRepository.observePaymentsBySubscriber(subscriberId),
            ledgerRepository.observeWindowsBySubscriber(subscriberId),
            ledgerRepository.observeAllocationsBySubscriber(subscriberId)
        ) { subscriber, plans, payments, windows, allocations ->
            val activePayments = payments.filterNot { it.isVoided }
            val plan = plans.firstOrNull { it.id == subscriber?.planId }
            val summary = subscriber?.let {
                BillingCalculator.calculateSubscriberAccount(
                    subscriber = it,
                    plan = plan,
                    payments = activePayments,
                    windows = windows
                )
            }
            AccountSnapshot(
                subscriber = subscriber,
                planName = plan?.name ?: "No plan",
                planPrice = plan?.price ?: 0.0,
                billingSummary = summary,
                subscriptionWindows = windows.map { window ->
                    SubscriptionLedger.withCalculatedStatuses(
                        window,
                        suspended = subscriber?.status == SubscriberStatus.SUSPENDED
                    )
                },
                paymentAllocations = allocations,
                payments = payments
            )
        }

    private val activitySnapshot: Flow<ActivitySnapshot> =
        combine(
            deviceRepository.observeDevicesBySubscriber(subscriberId),
            contactRepository.observeBySubscriber(subscriberId),
            reminderRepository.observeReminderLogsBySubscriber(subscriberId),
            templateRepository.observeTemplates(),
            notice
        ) { devices, contacts, reminders, templates, message ->
            ActivitySnapshot(devices, contacts, reminders, templates, message)
        }

    val uiState: StateFlow<SubscriberDetailUiState> =
        combine(
            accountSnapshot,
            activitySnapshot,
            downtimeStart,
            downtimeEnd
        ) { account, activity, start, end ->
            SubscriberDetailUiState(
                subscriber = account.subscriber,
                planName = account.planName,
                planPrice = account.planPrice,
                billingSummary = account.billingSummary,
                subscriptionWindows = account.subscriptionWindows,
                paymentAllocations = account.paymentAllocations,
                payments = account.payments,
                contacts = activity.contacts,
                devices = activity.devices,
                reminders = activity.reminders,
                templates = activity.templates,
                downtimeStartMillis = start,
                downtimeEndMillis = end,
                message = activity.message
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = SubscriberDetailUiState()
        )

    fun updateStatus(status: SubscriberStatus) {
        viewModelScope.launch {
            val subscriber = subscriberRepository.getSubscriberById(subscriberId) ?: return@launch
            if (status == SubscriberStatus.INACTIVE) {
                subscriberRepository.archiveSubscriber(
                    subscriberId = subscriberId,
                    reason = "Moved from boarding house or service ended",
                    archivedBy = "Admin"
                )
                notice.value = "Subscriber archived. History retained and billing stopped."
                return@launch
            }
            if (subscriber.isBillingLocked) {
                notice.value = "Inactive subscriber records are read-only"
                return@launch
            }
            subscriberRepository.updateSubscriber(
                subscriber.copy(status = status, updatedAt = System.currentTimeMillis())
            )
            notice.value = "Status updated to ${status.name}"
        }
    }

    fun awardExtraDays(daysText: String) {
        val days = daysText.toIntOrNull()
        if (days == null || days <= 0) {
            notice.value = "Enter extra days to award"
            return
        }
        viewModelScope.launch {
            subscriberRepository.awardExtraDays(subscriberId, days)
            notice.value = "$days extra days added"
        }
    }

    fun onDowntimeStartSelected(millis: Long) {
        downtimeStart.value = DateUtils.startOfDayMillis(millis)
    }

    fun onDowntimeEndSelected(millis: Long) {
        downtimeEnd.value = DateUtils.startOfDayMillis(millis)
    }

    fun applyDowntime() {
        val days = DateUtils.daysBetweenInclusive(downtimeStart.value, downtimeEnd.value)
        if (days <= 0) {
            notice.value = "Invalid date range"
            return
        }
        viewModelScope.launch {
            val subscriber = subscriberRepository.getSubscriberById(subscriberId) ?: return@launch
            subscriberRepository.updateSubscriber(
                subscriber.copy(
                    nextDueDateMillis = DateUtils.addDays(subscriber.nextDueDateMillis ?: subscriber.originalExpiryDateMillis ?: subscriber.subscriptionStartDateMillis, days),
                    downtimeDaysApplied = subscriber.downtimeDaysApplied + days,
                    updatedAt = System.currentTimeMillis()
                )
            )
            notice.value = "$days downtime days added back"
        }
    }

    fun addDevice(deviceName: String, macAddress: String, deviceType: DeviceType, notes: String) {
        if (deviceName.isBlank() || macAddress.isBlank()) {
            notice.value = "Device name and MAC address are required"
            return
        }
        viewModelScope.launch {
            deviceRepository.insert(
                DeviceRecordEntity(
                    subscriberId = subscriberId,
                    deviceName = deviceName.trim(),
                    macAddress = macAddress.trim().uppercase(),
                    deviceType = deviceType,
                    status = DeviceStatus.ALLOWED,
                    notes = notes.trim()
                )
            )
            notice.value = "Device record added"
        }
    }

    fun addContact(displayName: String, phoneNumber: String, label: String) {
        viewModelScope.launch {
            runCatching {
                contactRepository.addContact(
                    subscriberId = subscriberId,
                    displayName = displayName,
                    rawPhone = phoneNumber,
                    label = label
                )
            }.onSuccess {
                notice.value = "Contact added"
            }.onFailure { error ->
                notice.value = error.message ?: "Failed to add contact"
            }
        }
    }

    fun deleteDevice(deviceId: Long) {
        viewModelScope.launch {
            deviceRepository.deleteById(deviceId)
            notice.value = "Device record removed"
        }
    }

    fun logReminder(channel: ReminderChannel, templateKey: String, message: String) {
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
            notice.value = "${channel.name} reminder logged"
        }
    }

    fun consumeMessage() {
        notice.value = null
    }

    class Factory(
        private val subscriberId: Long,
        private val subscriberRepository: SubscriberRepository,
        private val planRepository: PlanRepository,
        private val paymentRepository: PaymentRepository,
        private val ledgerRepository: SubscriptionLedgerRepository,
        private val deviceRepository: DeviceRepository,
        private val reminderRepository: ReminderRepository,
        private val contactRepository: SubscriberContactRepository,
        private val templateRepository: TemplateRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SubscriberDetailViewModel(
                subscriberId = subscriberId,
                subscriberRepository = subscriberRepository,
                planRepository = planRepository,
                paymentRepository = paymentRepository,
                ledgerRepository = ledgerRepository,
                deviceRepository = deviceRepository,
                reminderRepository = reminderRepository,
                contactRepository = contactRepository,
                templateRepository = templateRepository
            ) as T
        }
    }
}
