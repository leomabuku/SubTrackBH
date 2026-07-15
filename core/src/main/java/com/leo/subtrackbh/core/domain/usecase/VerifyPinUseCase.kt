package com.leo.subtrackbh.core.domain.usecase

import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.data.repository.SettingsRepository

class VerifyPinUseCase(
    private val settingsRepository: SettingsRepository
) {
    suspend operator fun invoke(pin: String): Boolean =
        settingsRepository.verifyPin(Constants.DEFAULT_PIN_KEY, pin)
}
