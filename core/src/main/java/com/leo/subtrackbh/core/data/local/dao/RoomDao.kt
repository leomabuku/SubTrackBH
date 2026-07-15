package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.RoomEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RoomDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(room: RoomEntity): Long

    @Update
    suspend fun update(room: RoomEntity): Int

    @Delete
    suspend fun delete(room: RoomEntity): Int

    @Query("SELECT * FROM rooms ORDER BY label ASC")
    fun observeAll(): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms WHERE isActive = 1 ORDER BY label ASC")
    fun observeActive(): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms ORDER BY label ASC")
    suspend fun getAll(): List<RoomEntity>

    @Query("SELECT * FROM rooms WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): RoomEntity?

    @Query("SELECT * FROM rooms WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<RoomEntity>

    @Query("SELECT * FROM rooms ORDER BY updatedAt DESC")
    suspend fun getAllForSync(): List<RoomEntity>

    @Query("SELECT * FROM rooms WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RoomEntity?

    @Query("SELECT * FROM rooms WHERE label = :label LIMIT 1")
    suspend fun getByLabel(label: String): RoomEntity?

    @Query("UPDATE rooms SET isActive = 1 WHERE id = :id")
    suspend fun restore(id: Long): Int

    @Query("UPDATE rooms SET isActive = 0 WHERE id = :id")
    suspend fun archive(id: Long): Int

    @Transaction
    suspend fun upsert(room: RoomEntity): Long {
        return if (room.id > 0) {
            update(room)
            room.id
        } else {
            insert(room)
        }
    }
}
