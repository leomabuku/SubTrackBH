package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "message_templates",
    indices = [
        Index(value = ["key"], unique = true)
    ]
)
data class MessageTemplateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val key: String,
    val title: String,
    val body: String,
    val isDefault: Boolean = false,
    val category: TemplateCategory = TemplateCategory.GENERAL,
    val audience: TemplateAudience = TemplateAudience.SUBSCRIBER,
    val channel: TemplateChannel = TemplateChannel.ANY,
    val templateVersion: Int = 1,
    val isUserModified: Boolean = false,
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

enum class TemplateCategory {
    BILLING,
    PAYMENT,
    SERVICE,
    ACCOUNT,
    SUPPORT,
    GENERAL
}

enum class TemplateAudience { SUBSCRIBER, ADMIN }

enum class TemplateChannel { ANY, WHATSAPP, SMS, DOCUMENT }
