package com.leo.subtrackbh.feature.security.lockgate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.data.repository.SettingsRepository
import com.leo.subtrackbh.security.pin.PinManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LockGateUiState(
    val hasPin: Boolean = true,
    val pin: String = "",
    val confirmPin: String = "",
    val failedAttempts: Int = 0,
    val lockoutUntilMillis: Long? = null,
    val errorMessage: String? = null,
    val unlocked: Boolean = false,
    val loaded: Boolean = false
)

class LockGateViewModel(
    private val settingsRepository: SettingsRepository
) : ViewModel() {
    private val _state = MutableStateFlow(LockGateUiState())
    val state: StateFlow<LockGateUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.value = _state.value.copy(
                hasPin = settingsRepository.hasPin(Constants.DEFAULT_PIN_KEY),
                loaded = true
            )
        }
    }

    fun onPinChange(value: String) {
        _state.value = _state.value.copy(pin = value.filter { it.isDigit() }.take(6), errorMessage = null)
    }

    fun onConfirmPinChange(value: String) {
        _state.value = _state.value.copy(confirmPin = value.filter { it.isDigit() }.take(6), errorMessage = null)
    }

    fun unlockOrCreatePin() {
        val state = _state.value
        val now = System.currentTimeMillis()
        if ((state.lockoutUntilMillis ?: 0L) > now) {
            _state.value = state.copy(errorMessage = "Too many failed attempts. Try again shortly.")
            return
        }
        viewModelScope.launch {
            if (!state.hasPin) {
                if (!PinManager.isValidPinShape(state.pin)) {
                    _state.value = state.copy(errorMessage = "PIN must be 4 to 6 digits")
                    return@launch
                }
                if (state.pin != state.confirmPin) {
                    _state.value = state.copy(errorMessage = "PIN confirmation does not match")
                    return@launch
                }
                settingsRepository.savePin(Constants.DEFAULT_PIN_KEY, state.pin)
                _state.value = state.copy(hasPin = true, unlocked = true)
            } else {
                val ok = settingsRepository.verifyPin(Constants.DEFAULT_PIN_KEY, state.pin)
                _state.value = if (ok) {
                    state.copy(unlocked = true, failedAttempts = 0, lockoutUntilMillis = null)
                } else {
                    failedAttemptState(state, "Invalid PIN")
                }
            }
        }
    }

    fun consumeUnlocked() {
        _state.value = _state.value.copy(unlocked = false)
    }

    private fun failedAttemptState(state: LockGateUiState, message: String): LockGateUiState {
        val attempts = state.failedAttempts + 1
        return state.copy(
            failedAttempts = attempts,
            lockoutUntilMillis = if (attempts >= 5) System.currentTimeMillis() + 60_000L else null,
            errorMessage = if (attempts >= 5) "Too many failed attempts. Locked for 60 seconds." else message
        )
    }

    class Factory(
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            LockGateViewModel(settingsRepository) as T
    }
}
