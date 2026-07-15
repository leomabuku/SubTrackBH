package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionWindowDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(window: SubscriptionWindowEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(windows: List<SubscriptionWindowEntity>): List<Long>

    @Update
    suspend fun update(window: SubscriptionWindowEntity): Int

    @Delete
    suspend fun delete(window: SubscriptionWindowEntity): Int

    @Query("SELECT * FROM subscription_windows ORDER BY startDateMillis DESC")
    fun observeAll(): Flow<List<SubscriptionWindowEntity>>

    @Query("SELECT * FROM subscription_windows ORDER BY startDateMillis DESC")
    suspend fun getAll(): List<SubscriptionWindowEntity>

    @Query("SELECT * FROM subscription_windows WHERE subscriberId = :subscriberId ORDER BY startDateMillis DESC")
    fun observeBySubscriber(subscriberId: Long): Flow<List<SubscriptionWindowEntity>>

    @Query("SELECT * FROM subscription_windows WHERE subscriberId = :subscriberId ORDER BY startDateMillis DESC")
    suspend fun getBySubscriber(subscriberId: Long): List<SubscriptionWindowEntity>

    @Query("SELECT * FROM subscription_windows WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<SubscriptionWindowEntity>

    @Query("SELECT * FROM subscription_windows ORDER BY updatedAt DESC")
    suspend fun getAllForSync(): List<SubscriptionWindowEntity>

    @Query("SELECT COUNT(*) FROM subscription_windows WHERE subscriberId = :subscriberId")
    suspend fun countBySubscriber(subscriberId: Long): Int

    @Query("SELECT * FROM subscription_windows WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SubscriptionWindowEntity?

    @Query("SELECT * FROM subscription_windows WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): SubscriptionWindowEntity?
}
