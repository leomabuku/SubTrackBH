package com.leo.subtrackbh.core.domain.subscriber

import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Single source of truth for display/operational subscription status. */
object SubscriberStatusPolicy {
    private val manualOverrides = setOf(
        SubscriberStatus.SUSPENDED,
        SubscriberStatus.DISCONNECTED,
        SubscriberStatus.DISCONNECTED_MANUALLY,
        SubscriberStatus.INACTIVE
    )

    fun resolve(
        storedStatus: SubscriberStatus,
        expiryDateMillis: Long?,
        nowMillis: Long = System.currentTimeMillis(),
        expiringSoonDays: Int = 3,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): SubscriberStatus {
        if (storedStatus in manualOverrides) return storedStatus
        if (expiryDateMillis == null) return SubscriberStatus.INACTIVE

        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val expiry = Instant.ofEpochMilli(expiryDateMillis).atZone(zoneId).toLocalDate()
        val days = ChronoUnit.DAYS.between(today, expiry)
        return when {
            days < 0 -> SubscriberStatus.EXPIRED
            days <= expiringSoonDays.coerceAtLeast(0) -> SubscriberStatus.EXPIRING_SOON
            else -> SubscriberStatus.ACTIVE
        }
    }

    fun daysUntilExpiry(
        expiryDateMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val today: LocalDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val expiry: LocalDate = Instant.ofEpochMilli(expiryDateMillis).atZone(zoneId).toLocalDate()
        return ChronoUnit.DAYS.between(today, expiry)
    }
}
