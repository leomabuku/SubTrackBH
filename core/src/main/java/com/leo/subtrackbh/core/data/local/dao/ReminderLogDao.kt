package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.ReminderLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderLogDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ReminderLogEntity): Long

    @Update
    suspend fun update(log: ReminderLogEntity): Int

    @Query("SELECT * FROM reminder_logs ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ReminderLogEntity>>

    @Query("SELECT * FROM reminder_logs ORDER BY createdAt DESC")
    suspend fun getAll(): List<ReminderLogEntity>

    @Query("SELECT * FROM reminder_logs WHERE subscriberId = :subscriberId ORDER BY createdAt DESC")
    fun observeBySubscriber(subscriberId: Long): Flow<List<ReminderLogEntity>>

    @Query("SELECT COUNT(*) FROM reminder_logs WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM reminder_logs WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<ReminderLogEntity>

    @Query("SELECT * FROM reminder_logs ORDER BY updatedAt DESC")
    suspend fun getAllForSync(): List<ReminderLogEntity>

    @Query("SELECT * FROM reminder_logs WHERE id = :logId LIMIT 1")
    suspend fun getById(logId: Long): ReminderLogEntity?

    @Query("DELETE FROM reminder_logs WHERE createdAt < :timestamp")
    suspend fun deleteOlderThan(timestamp: Long): Int
}
