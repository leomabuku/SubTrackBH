package com.leo.subtrackbh.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.leo.subtrackbh.core.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PlatformV2Dao {
    @Upsert suspend fun saveUserAccount(value: UserAccountEntity)
    @Upsert suspend fun saveAccountLink(value: SubscriberAccountLinkEntity)
    @Upsert suspend fun saveAccountDevice(value: AccountDeviceEntity)
    @Upsert suspend fun saveConversation(value: ConversationEntity)
    @Upsert suspend fun saveMessage(value: ConversationMessageEntity)
    @Upsert suspend fun saveReadState(value: MessageReadStateEntity)
    @Upsert suspend fun saveAnnouncement(value: AnnouncementEntity)
    @Upsert suspend fun saveOperatingPeriod(value: OperatingPeriodEntity)
    @Upsert suspend fun saveNetworkDevice(value: NetworkDeviceEntity)
    @Upsert suspend fun saveRouterCommand(value: RouterCommandEntity)

    @Query("SELECT * FROM user_accounts WHERE uid = :uid") suspend fun userAccount(uid: String): UserAccountEntity?
    @Query("SELECT * FROM subscriber_account_links WHERE userUid = :uid") suspend fun accountLink(uid: String): SubscriberAccountLinkEntity?
    @Query("SELECT * FROM account_devices WHERE userUid = :uid ORDER BY lastSeenAt DESC") fun observeAccountDevices(uid: String): Flow<List<AccountDeviceEntity>>
    @Query("SELECT * FROM account_devices WHERE installationId = :id") suspend fun accountDevice(id: String): AccountDeviceEntity?
    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC") fun observeConversations(): Flow<List<ConversationEntity>>
    @Query("SELECT * FROM conversations WHERE userUid = :uid ORDER BY updatedAt DESC") fun observeConversations(uid: String): Flow<List<ConversationEntity>>
    @Query("SELECT * FROM conversation_messages WHERE conversationId = :conversationId ORDER BY createdAt") fun observeMessages(conversationId: String): Flow<List<ConversationMessageEntity>>
    @Query("SELECT * FROM operating_periods ORDER BY startsAt DESC") fun observeOperatingPeriods(): Flow<List<OperatingPeriodEntity>>
    @Query("SELECT * FROM operating_periods WHERE status = 'ACTIVE' LIMIT 1") suspend fun activeOperatingPeriod(): OperatingPeriodEntity?
    @Query("SELECT * FROM network_devices ORDER BY lastSeenAt DESC") fun observeNetworkDevices(): Flow<List<NetworkDeviceEntity>>
    @Query("SELECT * FROM router_commands ORDER BY requestedAt DESC") fun observeRouterCommands(): Flow<List<RouterCommandEntity>>
    @Query("UPDATE account_devices SET sessionStatus = 'REVOKED', revokedAt = :now, revokedBy = :actor, fcmToken = NULL, syncStatus = 'PENDING_SYNC', updatedAt = :now WHERE installationId = :id") suspend fun revokeDevice(id: String, actor: String, now: Long)
}
