package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "assets",
    indices = [
        Index(value = ["assetName"]),
        Index(value = ["category"]),
        Index(value = ["status"]),
        Index(value = ["assignedRoom"])
    ]
)
data class AssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val assetName: String,
    val category: String,
    val purchaseDate: Long,
    val purchasePrice: Double,
    val currentCondition: String,
    val location: String,
    val assignedRoom: String? = null,
    val serialNumber: String? = null,
    val warrantyEndDate: Long? = null,
    val notes: String = "",
    val status: AssetStatus = AssetStatus.ACTIVE,
    
    // Sync metadata
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class AssetStatus {
    ACTIVE,
    REPAIR,
    LOST,
    SOLD,
    RETIRED
}
