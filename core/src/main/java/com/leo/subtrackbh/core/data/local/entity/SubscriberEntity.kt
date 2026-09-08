package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.leo.subtrackbh.core.util.Constants
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "subscribers",
    foreignKeys = [
        ForeignKey(
            entity = PlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.SET_NULL,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["phoneNumber"]),
        Index(value = ["subscriberEmail"]),
        Index(value = ["roomLabel"]),
        Index(value = ["roomId"]),
        Index(value = ["lifecycleStatus"]),
        Index(value = ["accessStatus"]),
        Index(value = ["planId"])
    ]
)
data class SubscriberEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val fullName: String,
    val phoneNumber: String,
    val subscriberEmail: String = "",
    val roomLabel: String,
    val roomId: Long? = null,

    val planId: Long? = null,

    /**
     * Legacy compatibility status. New UI and business rules must use
     * [lifecycleStatus], [accessStatus], and the derived SubscriberAccountState.
     */
    val status: SubscriberStatus = SubscriberStatus.PENDING,
    val lifecycleStatus: SubscriberLifecycleStatus = SubscriberLifecycleStatus.CURRENT,
    val accessStatus: ServiceAccessStatus = ServiceAccessStatus.CONNECTED,
    val servicePolicyState: ServicePolicyState = ServicePolicyState.ACTIVE,
    val graceEndsAtMillis: Long? = null,
    val operatingPeriodId: String? = null,
    val accessChangedAtMillis: Long? = null,
    val accessReason: String = "",
    val accessChangedBy: String = "",
    val accessPausesBilling: Boolean = false,
    val terminatedAtMillis: Long? = null,
    val terminationReason: String = "",
    val terminatedBy: String = "",
    val terminationNote: String = "",
    val joinDateMillis: Long = System.currentTimeMillis(),

    val subscriptionStartDateMillis: Long = joinDateMillis,
    val installDateMillis: Long? = null,
    val originalExpiryDateMillis: Long? = null,
    val nextDueDateMillis: Long? = null,
    val lastPaymentDateMillis: Long? = null,
    val billingDurationDays: Int = Constants.DEFAULT_BILLING_DAYS,
    val downtimeDaysApplied: Int = 0,
    val extraCreditDays: Int = 0,
    val importedStatusLabel: String = "",
    val subscriberPinHash: String = "",
    val mustChangeSubscriberPin: Boolean = true,
    val suspensionPausesCountdown: Boolean = false,
    val suspendedAtMillis: Long? = null,
    val suspendedRemainingDays: Int? = null,

    val notes: String = "",
    val inactiveAt: Long? = null,
    val inactiveReason: String = "",
    val archivedBy: String = "",
    val archiveNote: String = "",
    val deviceName: String? = null,
    val macAddress: String? = null,
    val routerUsername: String? = null,
    val routerProfile: String? = null,
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val isBillingLocked: Boolean
        get() = lifecycleStatus == SubscriberLifecycleStatus.TERMINATED ||
            status == SubscriberStatus.INACTIVE || inactiveAt != null

    val isAccessBlocked: Boolean
        get() = accessStatus in setOf(ServiceAccessStatus.BLOCKED, ServiceAccessStatus.BLOCK_PENDING)
}

enum class SubscriberLifecycleStatus {
    CURRENT,
    TERMINATED
}

enum class ServiceAccessStatus {
    CONNECTED,
    GRACE_PERIOD,
    BLOCK_PENDING,
    BLOCKED,
    RESTORE_PENDING
}

enum class SubscriberStatus {
    ACTIVE,
    EXPIRING_SOON,
    EXPIRED,
    INACTIVE,
    PENDING,
    OVERDUE,
    SUSPENDED,
    DISCONNECTED,
    DISCONNECTED_MANUALLY
}
