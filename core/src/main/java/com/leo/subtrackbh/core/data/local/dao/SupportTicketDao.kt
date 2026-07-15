package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.SupportTicketEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SupportTicketDao {
    @Query("SELECT * FROM support_tickets ORDER BY createdAt DESC")
    fun getAll(): Flow<List<SupportTicketEntity>>

    @Query("SELECT * FROM support_tickets WHERE subscriberId = :subscriberId ORDER BY createdAt DESC")
    fun getBySubscriber(subscriberId: Long): Flow<List<SupportTicketEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(ticket: SupportTicketEntity): Long

    @Update
    suspend fun update(ticket: SupportTicketEntity): Int

    @Query("SELECT * FROM support_tickets WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<SupportTicketEntity>

    @Query("SELECT * FROM support_tickets ORDER BY updatedAt DESC")
    suspend fun getAllForSync(): List<SupportTicketEntity>

    @Query("SELECT * FROM support_tickets WHERE id = :id")
    suspend fun getById(id: Long): SupportTicketEntity?
}
