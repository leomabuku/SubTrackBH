package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.SubscriberContactEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriberContactDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(contact: SubscriberContactEntity): Long

    @Update
    suspend fun update(contact: SubscriberContactEntity): Int

    @Delete
    suspend fun delete(contact: SubscriberContactEntity): Int

    @Query("SELECT * FROM subscriber_contacts ORDER BY displayName ASC")
    fun observeAll(): Flow<List<SubscriberContactEntity>>

    @Query("SELECT * FROM subscriber_contacts ORDER BY displayName ASC")
    suspend fun getAll(): List<SubscriberContactEntity>

    @Query("SELECT * FROM subscriber_contacts WHERE subscriberId = :subscriberId ORDER BY isPrimary DESC, displayName ASC")
    fun observeBySubscriber(subscriberId: Long): Flow<List<SubscriberContactEntity>>

    @Query("SELECT * FROM subscriber_contacts WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<SubscriberContactEntity>

    @Query("SELECT * FROM subscriber_contacts ORDER BY updatedAt DESC")
    suspend fun getAllForSync(): List<SubscriberContactEntity>

    @Query("SELECT * FROM subscriber_contacts WHERE normalizedPhone = :phone LIMIT 1")
    suspend fun getByPhone(phone: String): SubscriberContactEntity?
}
