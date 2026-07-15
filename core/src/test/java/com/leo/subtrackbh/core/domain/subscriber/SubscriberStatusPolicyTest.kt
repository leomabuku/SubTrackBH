package com.leo.subtrackbh.core.domain.subscriber

import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class SubscriberStatusPolicyTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 7, 3)
    private val now = today.atStartOfDay(zone).toInstant().toEpochMilli()
    private fun millis(date: LocalDate) = date.atStartOfDay(zone).toInstant().toEpochMilli()

    @Test fun expiredWhenExpiryIsBeforeToday() = assertEquals(
        SubscriberStatus.EXPIRED,
        SubscriberStatusPolicy.resolve(SubscriberStatus.ACTIVE, millis(today.minusDays(1)), now, 3, zone)
    )

    @Test fun expiringSoonIncludesTodayAndThreshold() {
        assertEquals(SubscriberStatus.EXPIRING_SOON, SubscriberStatusPolicy.resolve(SubscriberStatus.ACTIVE, millis(today), now, 3, zone))
        assertEquals(SubscriberStatus.EXPIRING_SOON, SubscriberStatusPolicy.resolve(SubscriberStatus.ACTIVE, millis(today.plusDays(3)), now, 3, zone))
    }

    @Test fun activeAfterThreshold() = assertEquals(
        SubscriberStatus.ACTIVE,
        SubscriberStatusPolicy.resolve(SubscriberStatus.ACTIVE, millis(today.plusDays(4)), now, 3, zone)
    )

    @Test fun suspensionOverridesExpiry() = assertEquals(
        SubscriberStatus.SUSPENDED,
        SubscriberStatusPolicy.resolve(SubscriberStatus.SUSPENDED, millis(today.minusDays(30)), now, 3, zone)
    )
}
