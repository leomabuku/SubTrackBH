package com.leo.subtrackbh.subscriber.feature.login

import android.app.Activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.data.repository.SettingsRepository
import com.leo.subtrackbh.core.data.repository.SubscriberRepository
import com.leo.subtrackbh.core.security.pin.PinHasher
import com.leo.subtrackbh.core.security.pin.PinManager
import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.util.ValidationUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import kotlinx.coroutines.tasks.await
import com.leo.subtrackbh.subscriber.data.cloud.SubscriberCloudRepository

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isRegisterMode: Boolean = false,
    val phoneNumber: String = "",
    val pin: String = "",
    val newPin: String = "",
    val confirmPin: String = "",
    val changeRequiredSubscriberId: Long? = null,
    val unlockedSubscriberId: Long? = null,
    val failedAttempts: Int = 0,
    val lockoutUntilMillis: Long? = null,
    val errorMessage: String? = null,
    val noticeMessage: String? = null,
    val isCloudBusy: Boolean = false
)

class LoginViewModel(
    private val subscriberRepository: SubscriberRepository,
    private val settingsRepository: SettingsRepository,
    private val cloudRepository: SubscriberCloudRepository,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {
    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onPhoneChange(value: String) {
        _state.value = _state.value.copy(phoneNumber = value, errorMessage = null)
    }

    fun onEmailChange(value: String) {
        _state.value = _state.value.copy(email = value.trim(), errorMessage = null, noticeMessage = null)
    }

    fun onPasswordChange(value: String) {
        _state.value = _state.value.copy(password = value, errorMessage = null, noticeMessage = null)
    }

    fun toggleRegisterMode() {
        _state.value = _state.value.copy(
            isRegisterMode = !_state.value.isRegisterMode,
            errorMessage = null,
            noticeMessage = null
        )
    }

    fun onPinChange(value: String) {
        _state.value = _state.value.copy(pin = value.filter { it.isDigit() }.take(6), errorMessage = null)
    }

    fun onNewPinChange(value: String) {
        _state.value = _state.value.copy(newPin = value.filter { it.isDigit() }.take(6), errorMessage = null)
    }

    fun onConfirmPinChange(value: String) {
        _state.value = _state.value.copy(confirmPin = value.filter { it.isDigit() }.take(6), errorMessage = null)
    }

    fun login() {
        val currentState = _state.value
        val phone = ValidationUtils.normalizeZambianPhone(currentState.phoneNumber)
        if (phone.isBlank() || currentState.pin.isBlank()) {
            _state.value = currentState.copy(errorMessage = "Phone and PIN required")
            return
        }
        
        viewModelScope.launch {
            val subscriber = subscriberRepository.getSubscriberByPhone(phone)
            if (subscriber == null) {
                _state.value = currentState.copy(errorMessage = "Subscriber not found")
                return@launch
            }
            
            if (subscriber.subscriberPinHash.isBlank()) {
                _state.value = currentState.copy(
                    errorMessage = "Offline PIN is not configured. Sign in online or ask the administrator to create one."
                )
                return@launch
            }
            val ok = PinHasher.verify(currentState.pin, subscriber.subscriberPinHash)
            
            if (!ok) {
                _state.value = currentState.copy(errorMessage = "Invalid PIN")
            } else if (subscriber.mustChangeSubscriberPin) {
                _state.value = currentState.copy(changeRequiredSubscriberId = subscriber.id)
            } else {
                _state.value = currentState.copy(unlockedSubscriberId = subscriber.id)
            }
        }
    }

    fun submitEmailAccount() {
        val current = _state.value
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(current.email).matches() || current.password.length < 8) {
            _state.value = current.copy(errorMessage = "Enter a valid email and a password of at least 8 characters.")
            return
        }
        viewModelScope.launch {
            _state.value = current.copy(isCloudBusy = true, errorMessage = null, noticeMessage = null)
            try {
                if (current.isRegisterMode) {
                    val result = auth.createUserWithEmailAndPassword(current.email, current.password).await()
                    result.user?.sendEmailVerification()?.await()
                    auth.signOut()
                    _state.value = current.copy(
                        isCloudBusy = false,
                        isRegisterMode = false,
                        password = "",
                        noticeMessage = "Account created. Open the verification email, then sign in to link your subscriber record."
                    )
                } else {
                    val result = auth.signInWithEmailAndPassword(current.email, current.password).await()
                    require(result.user?.isEmailVerified == true) { "Verify your email before accessing subscriber records." }
                    unlockCloudAccount()
                }
            } catch (error: Exception) {
                auth.signOut()
                _state.value = current.copy(isCloudBusy = false, errorMessage = error.message ?: "Account sign-in failed")
            }
        }
    }

    fun sendPasswordReset() {
        val email = _state.value.email
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            _state.value = _state.value.copy(errorMessage = "Enter your email first.")
            return
        }
        viewModelScope.launch {
            runCatching { auth.sendPasswordResetEmail(email).await() }
                .onSuccess { _state.value = _state.value.copy(noticeMessage = "Password-reset email sent.", errorMessage = null) }
                .onFailure { _state.value = _state.value.copy(errorMessage = it.message ?: "Could not send reset email") }
        }
    }

    fun signInWithApple(activity: Activity) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isCloudBusy = true, errorMessage = null, noticeMessage = null)
            try {
                val provider = OAuthProvider.newBuilder("apple.com", auth).apply {
                    scopes = listOf("email", "name")
                }
                auth.startActivityForSignInWithProvider(activity, provider.build()).await()
                unlockCloudAccount()
            } catch (error: Exception) {
                auth.signOut()
                _state.value = _state.value.copy(isCloudBusy = false, errorMessage = error.message ?: "Apple sign-in failed")
            }
        }
    }

    private suspend fun unlockCloudAccount() {
        val subscriberId = cloudRepository.refreshForSignedInUser()
        _state.value = _state.value.copy(isCloudBusy = false, unlockedSubscriberId = subscriberId)
    }

    fun signInWithGoogle(idToken: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isCloudBusy = true, errorMessage = null)
            try {
                val credential = GoogleAuthProvider.getCredential(idToken, null)
                val result = auth.signInWithCredential(credential).await()
                require(result.user?.email?.isNotBlank() == true) { "Google account email is unavailable" }
                unlockCloudAccount()
            } catch (error: Exception) {
                auth.signOut()
                _state.value = _state.value.copy(isCloudBusy = false, errorMessage = error.message ?: "Cloud sign-in failed")
            }
        }
    }

    fun onGoogleSignInError(message: String) {
        _state.value = _state.value.copy(
            isCloudBusy = false,
            errorMessage = com.leo.subtrackbh.subscriber.auth.GoogleCredentialClient.friendlyError(message)
        )
    }

    fun saveNewPin() {
        val currentState = _state.value
        val id = currentState.changeRequiredSubscriberId ?: return
        if (!PinManager.isValidPinShape(currentState.newPin)) {
            _state.value = currentState.copy(errorMessage = "Invalid PIN format")
            return
        }
        if (currentState.newPin != currentState.confirmPin) {
            _state.value = currentState.copy(errorMessage = "PINs do not match")
            return
        }
        
        viewModelScope.launch {
            val subscriber = subscriberRepository.getSubscriberById(id) ?: return@launch
            subscriberRepository.updateSubscriber(
                subscriber.copy(
                    subscriberPinHash = PinHasher.hash(currentState.newPin),
                    mustChangeSubscriberPin = false,
                    updatedAt = System.currentTimeMillis()
                )
            )
            _state.value = currentState.copy(unlockedSubscriberId = id)
        }
    }

    class Factory(
        private val subscriberRepository: SubscriberRepository,
        private val settingsRepository: SettingsRepository,
        private val cloudRepository: SubscriberCloudRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            LoginViewModel(subscriberRepository, settingsRepository, cloudRepository) as T
    }
}
