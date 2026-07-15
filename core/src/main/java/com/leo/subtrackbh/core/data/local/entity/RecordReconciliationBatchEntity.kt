package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "record_reconciliation_batches",
    indices = [Index("subscriberId"), Index("createdAt"), Index("status")]
)
data class RecordReconciliationBatchEntity(
    @PrimaryKey val id: String,
    val subscriberId: Long,
    val reason: String,
    val beforeJson: String,
    val afterJson: String,
    val status: ReconciliationBatchStatus = ReconciliationBatchStatus.APPLIED,
    val performedBy: String = "Admin",
    val createdAt: Long = System.currentTimeMillis(),
    val reversedAt: Long? = null,
    val reversalReason: String? = null
)

enum class ReconciliationBatchStatus { APPLIED, REVERSED }
