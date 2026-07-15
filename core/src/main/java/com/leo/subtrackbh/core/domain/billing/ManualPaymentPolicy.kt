package com.leo.subtrackbh.core.domain.billing

import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class PaymentExpiryWindow(
    val oldExpiryDateMillis: Long?,
    val extensionStartMillis: Long,
    val newExpiryDateMillis: Long
)

/** Deterministic renewal policy for manually confirmed payments. */
object ManualPaymentPolicy {
    fun calculateExpiry(
        currentExpiryDateMillis: Long?,
        storedStatus: SubscriberStatus,
        durationDays: Int,
        paymentDateMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): PaymentExpiryWindow {
        require(durationDays > 0) { "Package duration must be greater than zero" }
        val paymentDate = Instant.ofEpochMilli(paymentDateMillis).atZone(zoneId).toLocalDate()
        val currentExpiry = currentExpiryDateMillis?.let {
            Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate()
        }
        val canExtendExisting = storedStatus !in setOf(
            SubscriberStatus.EXPIRED,
            SubscriberStatus.OVERDUE,
            SubscriberStatus.INACTIVE
        ) && currentExpiry != null && !currentExpiry.isBefore(paymentDate)
        val start: LocalDate = if (canExtendExisting) currentExpiry!! else paymentDate
        val newExpiry = start.plusDays(durationDays.toLong())
        return PaymentExpiryWindow(
            oldExpiryDateMillis = currentExpiryDateMillis,
            extensionStartMillis = start.atStartOfDay(zoneId).toInstant().toEpochMilli(),
            newExpiryDateMillis = newExpiry.atStartOfDay(zoneId).toInstant().toEpochMilli()
        )
    }
}
