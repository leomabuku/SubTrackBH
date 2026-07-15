package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.AccountingTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountingTransactionDao {
    @Query("SELECT * FROM accounting_transactions ORDER BY transactionDate DESC, id DESC")
    fun getAll(): Flow<List<AccountingTransactionEntity>>

    @Query("SELECT * FROM accounting_transactions WHERE subscriberId = :subscriberId ORDER BY transactionDate DESC")
    fun getBySubscriber(subscriberId: Long): Flow<List<AccountingTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: AccountingTransactionEntity): Long

    @Query("SELECT * FROM accounting_transactions WHERE id = :id")
    suspend fun getById(id: Long): AccountingTransactionEntity?

    @Query("SELECT * FROM accounting_transactions WHERE transactionNumber = :number")
    suspend fun getByNumber(number: String): AccountingTransactionEntity?

    @Query("SELECT * FROM accounting_transactions WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): AccountingTransactionEntity?

    @Query("SELECT * FROM accounting_transactions WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<AccountingTransactionEntity>

    @Update
    suspend fun update(transaction: AccountingTransactionEntity): Int

    @Query("DELETE FROM accounting_transactions WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
