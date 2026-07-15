package com.leo.subtrackbh.core.domain.usecase

import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.data.repository.SettingsRepository
import com.leo.subtrackbh.core.security.pin.PinManager

class SavePinUseCase(
    private val settingsRepository: SettingsRepository
) {
    suspend operator fun invoke(pin: String): Result<Unit> {
        if (!PinManager.isValidPinShape(pin)) {
            return Result.failure(IllegalArgumentException("PIN must be 4 to 6 digits"))
        }
        settingsRepository.savePin(Constants.DEFAULT_PIN_KEY, pin)
        return Result.success(Unit)
    }
}
