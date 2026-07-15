package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.leo.subtrackbh.core.util.Constants
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "plans",
    indices = [
        Index(value = ["name"], unique = true)
    ]
)
data class PlanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val name: String,
    val price: Double,
    val billingCycle: BillingCycle = BillingCycle.MONTHLY,
    val billingDurationDays: Int = Constants.DEFAULT_BILLING_DAYS,
    val allowedDevices: Int = 1,
    val extraDeviceFee: Double = 0.0,
    val maxDevices: Int? = null,
    val speedLabel: String = "",
    val downloadSpeedMbps: Int? = null,
    val uploadSpeedMbps: Int? = null,
    val routerProfileName: String? = null,
    val description: String = "",
    val isActive: Boolean = true,

    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class BillingCycle {
    WEEKLY,
    MONTHLY,
    CUSTOM
}
