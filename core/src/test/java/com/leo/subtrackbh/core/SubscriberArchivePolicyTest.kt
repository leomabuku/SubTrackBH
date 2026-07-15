package com.leo.subtrackbh.core

import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.domain.billing.ManualPaymentPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriberArchivePolicyTest {
    @Test
    fun inactiveSubscriberIsBillingLocked() {
        val subscriber = SubscriberEntity(
            fullName = "Former Resident",
            phoneNumber = "0970000000",
            roomLabel = "Former room",
            status = SubscriberStatus.INACTIVE,
            inactiveAt = 123L
        )

        assertTrue(subscriber.isBillingLocked)
    }

    @Test
    fun paymentPolicyDoesNotExtendInactiveSubscriberFromOldExpiry() {
        val result = ManualPaymentPolicy.calculateExpiry(
            currentExpiryDateMillis = 4_000_000_000L,
            storedStatus = SubscriberStatus.INACTIVE,
            durationDays = 30,
            paymentDateMillis = 2_000L,
            zoneId = java.time.ZoneOffset.UTC
        )

        assertEquals(0L, result.extensionStartMillis)
    }
}
