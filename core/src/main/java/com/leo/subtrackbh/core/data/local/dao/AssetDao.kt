package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.AssetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AssetDao {
    @Query("SELECT * FROM assets ORDER BY purchaseDate DESC")
    fun getAll(): Flow<List<AssetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(asset: AssetEntity): Long

    @Update
    suspend fun update(asset: AssetEntity): Int

    @Query("SELECT * FROM assets WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<AssetEntity>

    @Query("SELECT * FROM assets ORDER BY updatedAt DESC")
    suspend fun getAllForSync(): List<AssetEntity>

    @Query("SELECT * FROM assets WHERE id = :id")
    suspend fun getById(id: Long): AssetEntity?

    @Query("UPDATE assets SET deletedAt = :timestamp, syncStatus = 'PENDING_SYNC' WHERE id = :id")
    suspend fun softDelete(id: Long, timestamp: Long): Int
}
