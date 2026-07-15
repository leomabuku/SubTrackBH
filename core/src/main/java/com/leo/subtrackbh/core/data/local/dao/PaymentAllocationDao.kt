package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.PaymentAllocationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentAllocationDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(allocation: PaymentAllocationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(allocations: List<PaymentAllocationEntity>): List<Long>

    @Update
    suspend fun update(allocation: PaymentAllocationEntity): Int

    @Query("SELECT * FROM payment_allocations ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PaymentAllocationEntity>>

    @Query("SELECT * FROM payment_allocations ORDER BY createdAt DESC")
    suspend fun getAll(): List<PaymentAllocationEntity>

    @Query("SELECT * FROM payment_allocations WHERE subscriberId = :subscriberId ORDER BY createdAt DESC")
    fun observeBySubscriber(subscriberId: Long): Flow<List<PaymentAllocationEntity>>

    @Query("SELECT * FROM payment_allocations WHERE subscriberId = :subscriberId ORDER BY createdAt DESC")
    suspend fun getBySubscriber(subscriberId: Long): List<PaymentAllocationEntity>

    @Query("SELECT * FROM payment_allocations WHERE paymentId = :paymentId")
    suspend fun getByPayment(paymentId: Long): List<PaymentAllocationEntity>

    @Query("SELECT * FROM payment_allocations WHERE subscriptionWindowId = :windowId")
    suspend fun getByWindow(windowId: Long): List<PaymentAllocationEntity>

    @Query("SELECT * FROM payment_allocations WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<PaymentAllocationEntity>

    @Query("SELECT * FROM payment_allocations ORDER BY updatedAt DESC")
    suspend fun getAllForSync(): List<PaymentAllocationEntity>

    @Query("DELETE FROM payment_allocations WHERE paymentId = :paymentId")
    suspend fun deleteByPayment(paymentId: Long): Int

    @Query("DELETE FROM payment_allocations WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("SELECT * FROM payment_allocations WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): PaymentAllocationEntity?
}
