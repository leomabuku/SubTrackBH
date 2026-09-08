package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "subscription_windows",
    foreignKeys = [
        ForeignKey(
            entity = SubscriberEntity::class,
            parentColumns = ["id"],
            childColumns = ["subscriberId"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.SET_NULL,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["subscriberId"]),
        Index(value = ["planId"]),
        Index(value = ["startDateMillis"]),
        Index(value = ["endDateMillis"]),
        Index(value = ["paymentStatus"]),
        Index(value = ["dateStatus"])
    ]
)
data class SubscriptionWindowEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val subscriberId: Long,
    val planId: Long? = null,
    val planName: String,
    val startDateMillis: Long,
    val endDateMillis: Long,
    val durationDays: Int,
    val baseAmount: Double,
    val amountPaid: Double = 0.0,
    val discountAmount: Double = 0.0,
    val balance: Double = (baseAmount - amountPaid - discountAmount).coerceAtLeast(0.0),
    val paymentStatus: WindowPaymentStatus = WindowPaymentStatus.UNPAID,
    val dateStatus: WindowDateStatus = WindowDateStatus.QUEUED,
    val source: SubscriptionWindowSource = SubscriptionWindowSource.MANUAL,
    val sourceNotes: String = "",
    val operatingPeriodId: String? = null,
    val isVoided: Boolean = false,
    val voidReason: String? = null,
    val voidedAt: Long? = null,
    val voidBatchId: String? = null,
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class WindowPaymentStatus {
    PAID,
    PARTIAL,
    UNPAID
}

enum class WindowDateStatus {
    ACTIVE,
    QUEUED,
    OVERDUE,
    EXPIRED,
    SUSPENDED
}

enum class SubscriptionWindowSource {
    MANUAL,
    PAYMENT,
    IMPORT,
    REPAIR,
    DOWNTIME_ADJUSTMENT,
    AUTO_GENERATED
}
