package com.leo.subtrackbh.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.leo.subtrackbh.core.data.local.entity.ServiceEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ServiceEventDao {
    @Query("SELECT * FROM service_events WHERE subscriberId = :subscriberId ORDER BY effectiveAt DESC, id DESC")
    fun observeBySubscriber(subscriberId: Long): Flow<List<ServiceEventEntity>>

    @Query("SELECT * FROM service_events WHERE subscriberId = :subscriberId ORDER BY effectiveAt DESC, id DESC")
    suspend fun getBySubscriber(subscriberId: Long): List<ServiceEventEntity>

    @Query("SELECT * FROM service_events WHERE subscriberId = :subscriberId ORDER BY effectiveAt DESC, id DESC LIMIT 1")
    suspend fun getLatest(subscriberId: Long): ServiceEventEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(event: ServiceEventEntity): Long

    @Update
    suspend fun update(event: ServiceEventEntity): Int

    @Query("SELECT * FROM service_events WHERE syncStatus != 'SYNCED' ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<ServiceEventEntity>

    @Query("SELECT * FROM service_events WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): ServiceEventEntity?
}
