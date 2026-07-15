package com.leo.subtrackbh.feature.subscribers.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.util.ValidationUtils
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.local.entity.RoomEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.data.repository.PlanRepository
import com.leo.subtrackbh.core.data.repository.RoomRepository
import com.leo.subtrackbh.core.data.repository.SubscriberRepository
import com.leo.subtrackbh.domain.billing.BillingCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SubscriberFormState(
    val subscriberId: Long? = null,
    val fullName: String = "",
    val phoneNumber: String = "",
    val subscriberEmail: String = "",
    val roomLabel: String = "",
    val newRoomLabel: String = "",
    val selectedPlanId: Long? = null,
    val status: SubscriberStatus = SubscriberStatus.PENDING,
    val subscriptionStartDateMillis: Long = DateUtils.todayStartMillis(),
    val billingDurationDays: String = Constants.DEFAULT_BILLING_DAYS.toString(),
    val downtimeDaysApplied: Int = 0,
    val extraCreditDays: Int = 0,
    val importedStatusLabel: String = "",
    val notes: String = "",
    val isSaving: Boolean = false,
    val isEditing: Boolean = false,
    val errorMessage: String? = null,
    val saveSuccess: Boolean = false
)

class SubscriberFormViewModel(
    private val subscriberRepository: SubscriberRepository,
    private val planRepository: PlanRepository,
    private val roomRepository: RoomRepository,
    private val subscriberId: Long?
) : ViewModel() {

    private val _formState = MutableStateFlow(SubscriberFormState())
    val formState: StateFlow<SubscriberFormState> = _formState.asStateFlow()

    val plans: StateFlow<List<PlanEntity>> =
        planRepository.observeActivePlans().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val rooms: StateFlow<List<RoomEntity>> =
        roomRepository.observeActiveRooms().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        if (subscriberId != null) {
            loadSubscriber(subscriberId)
        }
    }

    private fun loadSubscriber(id: Long) {
        viewModelScope.launch {
            val subscriber = subscriberRepository.getSubscriberById(id) ?: return@launch
            _formState.value = SubscriberFormState(
                subscriberId = subscriber.id,
                fullName = subscriber.fullName,
                phoneNumber = subscriber.phoneNumber,
                subscriberEmail = subscriber.subscriberEmail,
                roomLabel = subscriber.roomLabel,
                selectedPlanId = subscriber.planId,
                status = subscriber.status,
                subscriptionStartDateMillis = subscriber.subscriptionStartDateMillis,
                billingDurationDays = subscriber.billingDurationDays.toString(),
                downtimeDaysApplied = subscriber.downtimeDaysApplied,
                extraCreditDays = subscriber.extraCreditDays,
                importedStatusLabel = subscriber.importedStatusLabel,
                notes = subscriber.notes,
                isEditing = true
            )
        }
    }

    fun onFullNameChange(value: String) {
        _formState.value = _formState.value.copy(fullName = value, errorMessage = null)
    }

    fun applyPickedContact(displayName: String?, phoneNumber: String) {
        val current = _formState.value
        _formState.value = current.copy(
            fullName = current.fullName.ifBlank { ValidationUtils.displayName(displayName.orEmpty()) },
            phoneNumber = ValidationUtils.normalizeZambianPhone(phoneNumber),
            errorMessage = null
        )
    }

    fun onPhoneNumberChange(value: String) {
        _formState.value = _formState.value.copy(phoneNumber = value, errorMessage = null)
    }

    fun onSubscriberEmailChange(value: String) {
        _formState.value = _formState.value.copy(subscriberEmail = value.trim(), errorMessage = null)
    }

    fun onRoomLabelChange(value: String) {
        _formState.value = _formState.value.copy(roomLabel = value, errorMessage = null)
    }

    fun onNewRoomLabelChange(value: String) {
        _formState.value = _formState.value.copy(newRoomLabel = value, errorMessage = null)
    }

    fun addRoomAndSelect() {
        val label = _formState.value.newRoomLabel.trim()
        if (label.isBlank()) {
            _formState.value = _formState.value.copy(errorMessage = "Room label is required")
            return
        }
        viewModelScope.launch {
            roomRepository.addRoom(label)
            _formState.value = _formState.value.copy(roomLabel = label, newRoomLabel = "", errorMessage = null)
        }
    }

    fun onPlanSelected(planId: Long?) {
        _formState.value = _formState.value.copy(selectedPlanId = planId, errorMessage = null)
    }

    fun onStatusSelected(status: SubscriberStatus) {
        _formState.value = _formState.value.copy(status = status, errorMessage = null)
    }

    fun onSubscriptionStartDateSelected(millis: Long) {
        _formState.value = _formState.value.copy(
            subscriptionStartDateMillis = DateUtils.startOfDayMillis(millis),
            errorMessage = null
        )
    }

    fun onBillingDurationDaysChange(value: String) {
        _formState.value = _formState.value.copy(
            billingDurationDays = value.filter { it.isDigit() }.take(3),
            errorMessage = null
        )
    }

    fun onNotesChange(value: String) {
        _formState.value = _formState.value.copy(notes = value, errorMessage = null)
    }

    fun saveSubscriber() {
        val state = _formState.value

        val validationError = ValidationUtils.required(state.fullName, "Full name")
            ?: ValidationUtils.required(state.roomLabel, "Room label")
            ?: ValidationUtils.positiveDays(state.billingDurationDays)
            ?: ValidationUtils.optionalPhone(state.phoneNumber)
        if (validationError != null) {
            _formState.value = state.copy(errorMessage = validationError)
            return
        }
        if (state.subscriberEmail.isNotBlank() && !android.util.Patterns.EMAIL_ADDRESS.matcher(state.subscriberEmail).matches()) {
            _formState.value = state.copy(errorMessage = "Enter a valid subscriber Google email")
            return
        }

        viewModelScope.launch {
            try {
                _formState.value = state.copy(isSaving = true, errorMessage = null)
                roomRepository.addRoom(state.roomLabel)
                val now = System.currentTimeMillis()
                val durationDays = state.billingDurationDays.toInt()
                val start = DateUtils.startOfDayMillis(state.subscriptionStartDateMillis)
                val existing = state.subscriberId?.let { subscriberRepository.getSubscriberById(it) }
                val downtimeDays = existing?.downtimeDaysApplied ?: state.downtimeDaysApplied
                val extraDays = existing?.extraCreditDays ?: state.extraCreditDays
                val originalExpiry = DateUtils.addDays(start, durationDays)
                val adjustedExpiry = DateUtils.addDays(
                    start,
                    BillingCalculator.effectiveCycleDays(durationDays, downtimeDays, extraDays)
                )
                val normalizedPhone = if (state.phoneNumber.isBlank()) "" else ValidationUtils.normalizeZambianPhone(state.phoneNumber)
                val normalizedName = ValidationUtils.displayName(state.fullName)

                val subscriber = if (existing != null) {
                    existing.copy(
                        fullName = normalizedName,
                        phoneNumber = normalizedPhone,
                        subscriberEmail = state.subscriberEmail.lowercase(),
                        roomLabel = state.roomLabel.trim(),
                        planId = state.selectedPlanId,
                        status = state.status,
                        subscriptionStartDateMillis = start,
                        originalExpiryDateMillis = originalExpiry,
                        nextDueDateMillis = adjustedExpiry,
                        billingDurationDays = durationDays,
                        notes = state.notes.trim(),
                        updatedAt = now
                    )
                } else {
                    SubscriberEntity(
                        fullName = normalizedName,
                        phoneNumber = normalizedPhone,
                        subscriberEmail = state.subscriberEmail.lowercase(),
                        roomLabel = state.roomLabel.trim(),
                        planId = state.selectedPlanId,
                        status = state.status,
                        joinDateMillis = start,
                        subscriptionStartDateMillis = start,
                        installDateMillis = start,
                        originalExpiryDateMillis = originalExpiry,
                        nextDueDateMillis = adjustedExpiry,
                        billingDurationDays = durationDays,
                        notes = state.notes.trim()
                    )
                }

                if (existing != null) {
                    if (state.status == SubscriberStatus.INACTIVE) {
                        subscriberRepository.archiveSubscriber(
                            subscriberId = existing.id,
                            reason = "Moved from boarding house or service ended",
                            note = state.notes,
                            archivedBy = "Admin"
                        )
                    } else {
                        subscriberRepository.updateSubscriber(subscriber)
                    }
                } else {
                    subscriberRepository.insertSubscriber(subscriber)
                }

                _formState.value = _formState.value.copy(isSaving = false, saveSuccess = true)
            } catch (e: Exception) {
                _formState.value = _formState.value.copy(
                    isSaving = false,
                    errorMessage = e.message ?: "Failed to save subscriber"
                )
            }
        }
    }

    fun consumeSaveSuccess() {
        _formState.value = _formState.value.copy(saveSuccess = false)
    }

    class Factory(
        private val subscriberRepository: SubscriberRepository,
        private val planRepository: PlanRepository,
        private val roomRepository: RoomRepository,
        private val subscriberId: Long?
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SubscriberFormViewModel(subscriberRepository, planRepository, roomRepository, subscriberId) as T
        }
    }
}
