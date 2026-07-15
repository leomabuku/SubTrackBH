package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.DocumentCounterEntity
import com.leo.subtrackbh.core.data.local.entity.DocumentNumberType

@Dao
interface DocumentCounterDao {
    @Query("SELECT * FROM document_counters WHERE documentType = :type AND year = :year LIMIT 1")
    suspend fun getCounter(type: DocumentNumberType, year: Int): DocumentCounterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(counter: DocumentCounterEntity): Long

    @Update
    suspend fun update(counter: DocumentCounterEntity): Int
}
