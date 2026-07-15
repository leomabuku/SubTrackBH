package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "payment_webhook_logs",
    indices = [
        Index(value = ["provider"]),
        Index(value = ["eventType"]),
        Index(value = ["processed"]),
        Index(value = ["createdAt"])
    ]
)
data class PaymentWebhookLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val provider: PaymentProvider,
    val eventType: String,
    val payloadJson: String,
    val signature: String,
    val verified: Boolean = false,
    val processed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val processedAt: Long? = null,
    val errorMessage: String? = null
)
