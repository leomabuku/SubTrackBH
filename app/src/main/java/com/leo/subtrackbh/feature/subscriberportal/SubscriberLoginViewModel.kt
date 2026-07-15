package com.leo.subtrackbh.feature.subscriberportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.BuildConfig
import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.util.ValidationUtils
import com.leo.subtrackbh.core.data.repository.SettingsRepository
import com.leo.subtrackbh.core.data.repository.SubscriberRepository
import com.leo.subtrackbh.security.pin.PinHasher
import com.leo.subtrackbh.security.pin.PinManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SubscriberLoginUiState(
    val phoneNumber: String = "",
    val pin: String = "",
    val newPin: String = "",
    val confirmPin: String = "",
    val changeRequiredSubscriberId: Long? = null,
    val unlockedSubscriberId: Long? = null,
    val failedAttempts: Int = 0,
    val lockoutUntilMillis: Long? = null,
    val errorMessage: String? = null
)

class SubscriberLoginViewModel(
    private val subscriberRepository: SubscriberRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {
    private val form = MutableStateFlow(SubscriberLoginUiState())
    val state: StateFlow<SubscriberLoginUiState> = form.asStateFlow()

    fun onPhoneChange(value: String) {
        form.value = form.value.copy(phoneNumber = value, errorMessage = null)
    }

    fun onPinChange(value: String) {
        form.value = form.value.copy(pin = value.filter { it.isDigit() }.take(6), errorMessage = null)
    }

    fun onNewPinChange(value: String) {
        form.value = form.value.copy(newPin = value.filter { it.isDigit() }.take(6), errorMessage = null)
    }

    fun onConfirmPinChange(value: String) {
        form.value = form.value.copy(confirmPin = value.filter { it.isDigit() }.take(6), errorMessage = null)
    }

    fun login() {
        val state = form.value
        val phone = ValidationUtils.normalizeZambianPhone(state.phoneNumber)
        if (phone.isBlank() || state.pin.isBlank()) {
            form.value = state.copy(errorMessage = "Phone number and PIN are required")
            return
        }
        val now = System.currentTimeMillis()
        if ((state.lockoutUntilMillis ?: 0L) > now) {
            form.value = state.copy(errorMessage = "Too many failed attempts. Try again shortly.")
            return
        }
        viewModelScope.launch {
            val subscriber = subscriberRepository.getSubscriberByPhone(phone)
            if (subscriber == null) {
                form.value = failedAttemptState(state, "No subscriber with that phone number")
                return@launch
            }
            val ok = if (subscriber.subscriberPinHash.isNotBlank()) {
                PinHasher.verify(state.pin, subscriber.subscriberPinHash)
            } else {
                settingsRepository.verifyPin(Constants.DEFAULT_SUBSCRIBER_PIN_KEY, state.pin) ||
                    (BuildConfig.DEBUG &&
                    state.pin == Constants.FALLBACK_SUBSCRIBER_PIN
                    )
            }
            if (!ok) {
                form.value = failedAttemptState(state, "Invalid subscriber PIN")
            } else if (subscriber.subscriberPinHash.isBlank() || subscriber.mustChangeSubscriberPin) {
                form.value = state.copy(changeRequiredSubscriberId = subscriber.id, failedAttempts = 0, lockoutUntilMillis = null, errorMessage = null)
            } else {
                form.value = state.copy(unlockedSubscriberId = subscriber.id, failedAttempts = 0, lockoutUntilMillis = null, errorMessage = null)
            }
        }
    }

    fun saveNewPin() {
        val state = form.value
        val id = state.changeRequiredSubscriberId ?: return
        if (!PinManager.isValidPinShape(state.newPin)) {
            form.value = state.copy(errorMessage = "New PIN must be 4 to 6 digits")
            return
        }
        if (state.newPin != state.confirmPin) {
            form.value = state.copy(errorMessage = "PIN confirmation does not match")
            return
        }
        viewModelScope.launch {
            val subscriber = subscriberRepository.getSubscriberById(id) ?: return@launch
            subscriberRepository.updateSubscriber(
                subscriber.copy(
                    subscriberPinHash = PinHasher.hash(state.newPin),
                    mustChangeSubscriberPin = false,
                    updatedAt = System.currentTimeMillis()
                )
            )
            form.value = state.copy(unlockedSubscriberId = id, errorMessage = null)
        }
    }

    fun consumeUnlocked() {
        form.value = form.value.copy(unlockedSubscriberId = null)
    }

    private fun failedAttemptState(state: SubscriberLoginUiState, message: String): SubscriberLoginUiState {
        val attempts = state.failedAttempts + 1
        return state.copy(
            failedAttempts = attempts,
            lockoutUntilMillis = if (attempts >= 5) System.currentTimeMillis() + 60_000L else null,
            errorMessage = if (attempts >= 5) "Too many failed attempts. Locked for 60 seconds." else message
        )
    }

    class Factory(
        private val subscriberRepository: SubscriberRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SubscriberLoginViewModel(subscriberRepository, settingsRepository) as T
    }
}
