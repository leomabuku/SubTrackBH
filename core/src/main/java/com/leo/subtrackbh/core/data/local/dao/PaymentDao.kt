package com.leo.subtrackbh.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(payment: PaymentEntity): Long

    @Update
    suspend fun update(payment: PaymentEntity): Int

    @Query("SELECT * FROM payments ORDER BY paidAt DESC")
    fun observeAll(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments ORDER BY paidAt DESC")
    suspend fun getAll(): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE subscriberId = :subscriberId ORDER BY paidAt DESC")
    fun observeBySubscriber(subscriberId: Long): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE subscriberId = :subscriberId ORDER BY paidAt DESC")
    suspend fun getBySubscriber(subscriberId: Long): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): PaymentEntity?

    @Query("SELECT * FROM payments WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<PaymentEntity>

    @Query("SELECT * FROM payments ORDER BY updatedAt DESC")
    suspend fun getAllForSync(): List<PaymentEntity>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM payments WHERE isVoided = 0")
    fun observeTotalRevenue(): Flow<Double>

    @Query("""
        SELECT COALESCE(SUM(amount), 0) FROM payments
        WHERE paidAt BETWEEN :startMillis AND :endMillis AND isVoided = 0
    """)
    suspend fun getRevenueBetween(startMillis: Long, endMillis: Long): Double

    @Query("DELETE FROM payments WHERE id = :paymentId")
    suspend fun deleteById(paymentId: Long): Int

    @Query("SELECT * FROM payments WHERE id = :paymentId")
    suspend fun getById(paymentId: Long): PaymentEntity?
}
