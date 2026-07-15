package com.leo.subtrackbh.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.leo.subtrackbh.core.data.local.entity.ExpenseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expense: ExpenseEntity): Long

    @Update
    suspend fun update(expense: ExpenseEntity): Int

    @Query("SELECT * FROM expenses ORDER BY spentAt DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY spentAt DESC")
    suspend fun getAll(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): ExpenseEntity?

    @Query("SELECT * FROM expenses WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses ORDER BY updatedAt DESC")
    suspend fun getAllForSync(): List<ExpenseEntity>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM expenses WHERE isVoided = 0")
    fun observeTotalExpenses(): Flow<Double>

    @Query("""
        SELECT COALESCE(SUM(amount), 0) FROM expenses
        WHERE spentAt BETWEEN :startMillis AND :endMillis AND isVoided = 0
    """)
    suspend fun getExpensesBetween(startMillis: Long, endMillis: Long): Double
}
