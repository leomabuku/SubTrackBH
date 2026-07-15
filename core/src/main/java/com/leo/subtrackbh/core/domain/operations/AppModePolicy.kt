package com.leo.subtrackbh.core.domain.operations

enum class AppMode { SETUP_MODE, LIVE_MODE }

enum class SensitiveAction {
    PAYMENT_EDIT,
    PAYMENT_VOID_OR_REVERSAL,
    EXPIRY_DATE_CHANGE,
    PACKAGE_PRICE_CHANGE,
    SUBSCRIBER_SUSPENSION_OR_DISCONNECTION,
    DOWNTIME_CREDIT_APPLICATION,
    DATA_EXPORT,
    SETTINGS_CHANGE
}

object AppModePolicy {
    fun requiresReason(mode: AppMode, action: SensitiveAction): Boolean = mode == AppMode.LIVE_MODE

    fun validateReason(mode: AppMode, action: SensitiveAction, reason: String?) {
        if (requiresReason(mode, action)) {
            require(!reason.isNullOrBlank()) { "A reason is required in Live Mode" }
        }
    }

    fun allowsHardDelete(mode: AppMode): Boolean = mode == AppMode.SETUP_MODE
}
