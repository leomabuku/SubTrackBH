package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.DeviceRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DeviceRecordDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(device: DeviceRecordEntity): Long

    @Update
    suspend fun update(device: DeviceRecordEntity): Int

    @Delete
    suspend fun delete(device: DeviceRecordEntity): Int

    @Query("SELECT * FROM device_records ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<DeviceRecordEntity>>

    @Query("SELECT * FROM device_records ORDER BY addedAt DESC")
    suspend fun getAll(): List<DeviceRecordEntity>

    @Query("SELECT * FROM device_records WHERE subscriberId = :subscriberId ORDER BY addedAt DESC")
    fun observeBySubscriber(subscriberId: Long): Flow<List<DeviceRecordEntity>>

    @Query("SELECT * FROM device_records WHERE subscriberId = :subscriberId ORDER BY addedAt DESC")
    suspend fun getBySubscriber(subscriberId: Long): List<DeviceRecordEntity>

    @Query("SELECT * FROM device_records WHERE macAddress = :mac LIMIT 1")
    suspend fun getByMac(mac: String): DeviceRecordEntity?

    @Query("SELECT * FROM device_records WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): DeviceRecordEntity?

    @Query("SELECT * FROM device_records WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<DeviceRecordEntity>

    @Query("SELECT * FROM device_records ORDER BY updatedAt DESC")
    suspend fun getAllForSync(): List<DeviceRecordEntity>

    @Query("SELECT COUNT(*) FROM device_records WHERE subscriberId = :subscriberId AND status = 'ALLOWED'")
    fun observeCountBySubscriber(subscriberId: Long): Flow<Int>

    @Query("SELECT * FROM device_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DeviceRecordEntity?

    @Query("DELETE FROM device_records WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
