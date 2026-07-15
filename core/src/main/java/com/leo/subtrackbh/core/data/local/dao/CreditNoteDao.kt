package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.CreditNoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CreditNoteDao {
    @Query("SELECT * FROM credit_notes ORDER BY appliedAt DESC")
    fun getAll(): Flow<List<CreditNoteEntity>>

    @Query("SELECT * FROM credit_notes WHERE subscriberId = :subscriberId ORDER BY appliedAt DESC")
    fun getBySubscriber(subscriberId: Long): Flow<List<CreditNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(creditNote: CreditNoteEntity): Long

    @Update
    suspend fun update(creditNote: CreditNoteEntity): Int

    @Query("SELECT * FROM credit_notes WHERE id = :id")
    suspend fun getById(id: Long): CreditNoteEntity?
}
