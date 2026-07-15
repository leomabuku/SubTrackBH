package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "reconciliation_lines",
    foreignKeys = [
        ForeignKey(
            entity = ReconciliationSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["sessionId"]),
        Index(value = ["paymentMethod"])
    ]
)
data class ReconciliationLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val paymentMethod: PaymentMethod,
    val appRecordedAmount: Double,
    val actualAmount: Double,
    val difference: Double = actualAmount - appRecordedAmount,
    val notes: String = ""
)
