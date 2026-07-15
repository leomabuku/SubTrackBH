package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.ReceiptEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReceiptDao {
    @Query("SELECT * FROM receipts ORDER BY receivedAt DESC")
    fun getAll(): Flow<List<ReceiptEntity>>

    @Query("SELECT * FROM receipts WHERE subscriberId = :subscriberId ORDER BY receivedAt DESC")
    fun getBySubscriber(subscriberId: Long): Flow<List<ReceiptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(receipt: ReceiptEntity): Long

    @Query("SELECT * FROM receipts WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): ReceiptEntity?

    @Query("SELECT * FROM receipts WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<ReceiptEntity>

    @Update
    suspend fun update(receipt: ReceiptEntity): Int

    @Query("SELECT * FROM receipts WHERE id = :id")
    suspend fun getById(id: Long): ReceiptEntity?

    @Query("SELECT * FROM receipts WHERE paymentId = :paymentId")
    fun getByPayment(paymentId: Long): Flow<List<ReceiptEntity>>

    @Query("DELETE FROM receipts WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
