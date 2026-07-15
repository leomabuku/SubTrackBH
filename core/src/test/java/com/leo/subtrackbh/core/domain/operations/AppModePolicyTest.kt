package com.leo.subtrackbh.core.domain.operations

import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AppModePolicyTest {
    @Test fun liveModeRequiresReasonsForSensitiveActions() {
        assertTrue(AppModePolicy.requiresReason(AppMode.LIVE_MODE, SensitiveAction.PAYMENT_EDIT))
        assertThrows(IllegalArgumentException::class.java) {
            AppModePolicy.validateReason(AppMode.LIVE_MODE, SensitiveAction.PAYMENT_EDIT, "")
        }
    }

    @Test fun setupModeAllowsCorrectionsWithoutReason() {
        assertFalse(AppModePolicy.requiresReason(AppMode.SETUP_MODE, SensitiveAction.PAYMENT_EDIT))
        AppModePolicy.validateReason(AppMode.SETUP_MODE, SensitiveAction.PAYMENT_EDIT, null)
    }
}
