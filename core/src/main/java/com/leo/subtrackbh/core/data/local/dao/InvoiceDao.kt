package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.InvoiceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InvoiceDao {
    @Query("SELECT * FROM invoices ORDER BY issuedAt DESC")
    fun getAll(): Flow<List<InvoiceEntity>>

    @Query("SELECT * FROM invoices WHERE subscriberId = :subscriberId ORDER BY issuedAt DESC")
    fun getBySubscriber(subscriberId: Long): Flow<List<InvoiceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(invoice: InvoiceEntity): Long

    @Query("SELECT * FROM invoices WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): InvoiceEntity?

    @Query("SELECT * FROM invoices WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<InvoiceEntity>

    @Update
    suspend fun update(invoice: InvoiceEntity): Int

    @Query("SELECT * FROM invoices WHERE id = :id")
    suspend fun getById(id: Long): InvoiceEntity?

    @Query("SELECT * FROM invoices WHERE invoiceNumber = :number")
    suspend fun getByNumber(number: String): InvoiceEntity?

    @Query("DELETE FROM invoices WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
