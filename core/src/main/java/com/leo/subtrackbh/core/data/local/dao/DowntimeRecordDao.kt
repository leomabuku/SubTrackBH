package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.DowntimeRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DowntimeRecordDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: DowntimeRecordEntity): Long

    @Update
    suspend fun update(record: DowntimeRecordEntity): Int

    @Delete
    suspend fun delete(record: DowntimeRecordEntity): Int

    @Query("SELECT * FROM downtime_records ORDER BY startDateMillis DESC")
    fun observeAll(): Flow<List<DowntimeRecordEntity>>

    @Query("SELECT * FROM downtime_records ORDER BY startDateMillis DESC")
    suspend fun getAll(): List<DowntimeRecordEntity>

    @Query("SELECT * FROM downtime_records WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<DowntimeRecordEntity>

    @Query("SELECT * FROM downtime_records ORDER BY updatedAt DESC")
    suspend fun getAllForSync(): List<DowntimeRecordEntity>

    @Query("SELECT * FROM downtime_records WHERE id = :recordId LIMIT 1")
    suspend fun getById(recordId: Long): DowntimeRecordEntity?

    @Query("SELECT COUNT(*) FROM downtime_records WHERE isConfirmed = 1 AND isApplied = 0")
    fun observePendingCount(): Flow<Int>
}
