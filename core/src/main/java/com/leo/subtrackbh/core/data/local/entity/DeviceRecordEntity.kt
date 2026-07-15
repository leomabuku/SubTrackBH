package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "device_records",
    foreignKeys = [
        ForeignKey(
            entity = SubscriberEntity::class,
            parentColumns = ["id"],
            childColumns = ["subscriberId"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["subscriberId"]),
        Index(value = ["macAddress"], unique = true)
    ]
)
data class DeviceRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val subscriberId: Long,
    val deviceName: String,
    val macAddress: String,
    val deviceType: DeviceType = DeviceType.OTHER,
    val status: DeviceStatus = DeviceStatus.ALLOWED,
    val billable: Boolean = false,
    val monthlyFee: Double = 0.0,
    val requestedBySubscriber: Boolean = false,
    val approvedAt: Long? = null,
    val approvedBy: String = "",

    val addedAt: Long = System.currentTimeMillis(),
    val revokedAt: Long? = null,
    val notes: String = "",
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

enum class DeviceType {
    PHONE,
    LAPTOP,
    TABLET,
    TV,
    ROUTER,
    OTHER
}

enum class DeviceStatus {
    ALLOWED,
    BLOCKED,
    REVOKED
}
