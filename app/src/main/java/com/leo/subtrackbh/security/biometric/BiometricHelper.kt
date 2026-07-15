package com.leo.subtrackbh.security.biometric

import android.content.Context
import androidx.biometric.BiometricManager

object BiometricHelper {
    fun isBiometricReady(context: Context): Boolean =
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
}
