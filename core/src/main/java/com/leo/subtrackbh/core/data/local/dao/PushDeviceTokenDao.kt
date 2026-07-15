package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.PushDeviceTokenEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PushDeviceTokenDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(token: PushDeviceTokenEntity): Long

    @Update
    suspend fun update(token: PushDeviceTokenEntity): Int

    @Query("SELECT * FROM push_device_tokens WHERE targetRole = :role")
    fun observeByRole(role: String): Flow<List<PushDeviceTokenEntity>>

    @Query("SELECT * FROM push_device_tokens WHERE subscriberId = :subscriberId")
    fun observeBySubscriber(subscriberId: Long): Flow<List<PushDeviceTokenEntity>>

    @Query("SELECT * FROM push_device_tokens WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<PushDeviceTokenEntity>

    @Query("SELECT * FROM push_device_tokens ORDER BY updatedAt DESC")
    suspend fun getAllForSync(): List<PushDeviceTokenEntity>

    @Query("SELECT * FROM push_device_tokens WHERE token = :token LIMIT 1")
    suspend fun getByToken(token: String): PushDeviceTokenEntity?

    @Query("DELETE FROM push_device_tokens WHERE token = :token")
    suspend fun deleteByToken(token: String): Int
}
