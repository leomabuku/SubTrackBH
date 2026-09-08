package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class UserRole { OWNER, ADMIN, ACCOUNTANT, SUPPORT_AGENT, SUBSCRIBER }
enum class AccountLinkStatus { UNLINKED, PENDING_APPROVAL, LINKED, SUSPENDED, TERMINATED }
enum class AccountSessionStatus { ACTIVE, REVOKED, EXPIRED }
enum class ConversationStatus { OPEN, WAITING_FOR_ADMIN, WAITING_FOR_SUBSCRIBER, RESOLVED, CLOSED }
enum class ConversationCategory { CONNECTION_PROBLEM, PAYMENT_ISSUE, ACCOUNT_BILLING, DEVICE_PROBLEM, GENERAL_QUESTION, OTHER }
enum class MessageSenderRole { OWNER, ADMIN, SUPPORT_AGENT, SUBSCRIBER, SYSTEM }
enum class OperatingPeriodStatus { DRAFT, ACTIVE, CLOSED, ARCHIVED }
enum class RouterMode { MOCK, CONFIG_REQUIRED, REAL }
enum class RouterCommandAction { BLOCK, RESTORE, DISCONNECT_DEVICE, REFRESH_CLIENTS }
enum class RouterCommandStatus { PENDING, SUCCEEDED, FAILED, TIMED_OUT }
enum class ServicePolicyState { ACTIVE, GRACE_PERIOD, BLOCK_PENDING, BLOCKED, RESTORE_PENDING }

@Serializable
@Entity(tableName = "user_accounts", indices = [Index("email"), Index("status")])
data class UserAccountEntity(
    @PrimaryKey val uid: String,
    val email: String,
    val emailVerified: Boolean = false,
    val fullName: String = "",
    val phoneNumber: String = "",
    val rolesCsv: String = UserRole.SUBSCRIBER.name,
    val status: AccountLinkStatus = AccountLinkStatus.UNLINKED,
    val disabled: Boolean = false,
    val remoteId: String? = uid,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "subscriber_account_links", indices = [Index("subscriberId"), Index("status")])
data class SubscriberAccountLinkEntity(
    @PrimaryKey val userUid: String,
    val subscriberId: Long? = null,
    val subscriberRemoteId: String? = null,
    val status: AccountLinkStatus = AccountLinkStatus.PENDING_APPROVAL,
    val claimedEmail: String = "",
    val claimedPhone: String = "",
    val requestedAt: Long = System.currentTimeMillis(),
    val approvedAt: Long? = null,
    val approvedBy: String? = null,
    val remoteId: String? = userUid,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "account_devices", indices = [Index("userUid"), Index("subscriberId"), Index("sessionStatus")])
data class AccountDeviceEntity(
    @PrimaryKey val installationId: String,
    val userUid: String,
    val subscriberId: Long? = null,
    val subscriberRemoteId: String? = null,
    val manufacturer: String = "",
    val model: String = "",
    val platform: String = "ANDROID",
    val osVersion: String = "",
    val sdkVersion: Int? = null,
    val appVersion: String = "",
    val appBuild: String = "",
    val locale: String = "",
    val timezone: String = "",
    val fcmToken: String? = null,
    val sessionStatus: AccountSessionStatus = AccountSessionStatus.ACTIVE,
    val firstSeenAt: Long = System.currentTimeMillis(),
    val lastSeenAt: Long = System.currentTimeMillis(),
    val lastAuthenticatedAt: Long = System.currentTimeMillis(),
    val revokedAt: Long? = null,
    val revokedBy: String? = null,
    val remoteId: String? = installationId,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "conversations", indices = [Index("subscriberId"), Index("userUid"), Index("status"), Index("updatedAt")])
data class ConversationEntity(
    @PrimaryKey val id: String,
    val subscriberId: Long? = null,
    val subscriberRemoteId: String? = null,
    val userUid: String,
    val category: ConversationCategory,
    val subject: String,
    val status: ConversationStatus = ConversationStatus.WAITING_FOR_ADMIN,
    val priority: SupportTicketPriority = SupportTicketPriority.NORMAL,
    val latestMessagePreview: String = "",
    val unreadByAdmin: Int = 0,
    val unreadBySubscriber: Int = 0,
    val resolvedAt: Long? = null,
    val remoteId: String? = id,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "conversation_messages", indices = [Index("conversationId"), Index("senderUid"), Index("createdAt")])
data class ConversationMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val senderUid: String,
    val senderRole: MessageSenderRole,
    val body: String,
    val attachmentName: String? = null,
    val attachmentMimeType: String? = null,
    val attachmentRemotePath: String? = null,
    val editedAt: Long? = null,
    val deletedAt: Long? = null,
    val remoteId: String? = id,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "message_read_states", primaryKeys = ["messageId", "userUid"], indices = [Index("userUid")])
data class MessageReadStateEntity(val messageId: String, val userUid: String, val readAt: Long)

@Serializable
@Entity(tableName = "announcements", indices = [Index("audience"), Index("createdAt")])
data class AnnouncementEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val audience: String,
    val targetIdsCsv: String = "",
    val createdBy: String,
    val sendPush: Boolean = true,
    val remoteId: String? = id,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "operating_periods", indices = [Index("status"), Index("startsAt")])
data class OperatingPeriodEntity(
    @PrimaryKey val id: String,
    val name: String,
    val status: OperatingPeriodStatus,
    val startsAt: Long,
    val endsAt: Long? = null,
    val previousPeriodId: String? = null,
    val backupId: String,
    val carrySubscribers: Boolean = false,
    val carryRooms: Boolean = true,
    val carryPlans: Boolean = true,
    val carryTemplates: Boolean = true,
    val carrySettings: Boolean = true,
    val carryActiveSubscriptions: Boolean = false,
    val createdBy: String,
    val remoteId: String? = id,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/** Router-observed device. It is deliberately separate from [AccountDeviceEntity]. */
@Serializable
@Entity(tableName = "network_devices", indices = [Index("subscriberId"), Index("connectionState"), Index("simulated")])
data class NetworkDeviceEntity(
    @PrimaryKey val id: String,
    val subscriberId: Long? = null,
    val subscriberRemoteId: String? = null,
    val macAddress: String,
    val ipAddress: String = "",
    val hostname: String = "",
    val connectionState: String = "DISCONNECTED",
    val firstSeenAt: Long = System.currentTimeMillis(),
    val lastSeenAt: Long = System.currentTimeMillis(),
    val downloadBytes: Long = 0,
    val uploadBytes: Long = 0,
    val simulated: Boolean = true,
    val remoteId: String? = id,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "router_commands", indices = [Index("subscriberId"), Index("status"), Index("requestedAt")])
data class RouterCommandEntity(
    @PrimaryKey val id: String,
    val subscriberId: Long? = null,
    val subscriberRemoteId: String? = null,
    val action: RouterCommandAction,
    val status: RouterCommandStatus = RouterCommandStatus.PENDING,
    val routerMode: RouterMode = RouterMode.MOCK,
    val reason: String,
    val failureReason: String? = null,
    val requestedBy: String,
    val requestedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val remoteId: String? = id,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val updatedAt: Long = System.currentTimeMillis()
)
