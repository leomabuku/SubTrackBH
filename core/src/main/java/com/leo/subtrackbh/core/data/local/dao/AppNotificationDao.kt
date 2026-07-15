package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.AppNotificationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AppNotificationDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(notification: AppNotificationEntity): Long

    @Update
    suspend fun update(notification: AppNotificationEntity): Int

    @Query("SELECT * FROM app_notifications WHERE targetRole = :role ORDER BY createdAt DESC")
    fun observeByRole(role: String): Flow<List<AppNotificationEntity>>

    @Query("SELECT * FROM app_notifications ORDER BY createdAt DESC")
    suspend fun getAll(): List<AppNotificationEntity>

    @Query("SELECT * FROM app_notifications WHERE targetRole = 'ADMIN' AND readAt IS NULL ORDER BY createdAt DESC")
    suspend fun getUnreadAdmin(): List<AppNotificationEntity>

    @Query("SELECT * FROM app_notifications WHERE subscriberId = :subscriberId ORDER BY createdAt DESC")
    fun observeBySubscriber(subscriberId: Long): Flow<List<AppNotificationEntity>>

    @Query("SELECT * FROM app_notifications WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<AppNotificationEntity>

    @Query("SELECT * FROM app_notifications ORDER BY updatedAt DESC")
    suspend fun getAllForSync(): List<AppNotificationEntity>

    @Query("UPDATE app_notifications SET readAt = :timestamp WHERE id = :id")
    suspend fun markAsRead(id: Long, timestamp: Long): Int

    @Query("UPDATE app_notifications SET readAt = :timestamp WHERE targetRole = :role AND readAt IS NULL")
    suspend fun markAllAsReadForRole(role: String, timestamp: Long): Int

    @Query("SELECT COUNT(*) FROM app_notifications WHERE targetRole = :role AND readAt IS NULL")
    fun observeUnreadCountByRole(role: String): Flow<Int>

    @Query("DELETE FROM app_notifications WHERE createdAt < :timestamp")
    suspend fun deleteOlderThan(timestamp: Long): Int
}
