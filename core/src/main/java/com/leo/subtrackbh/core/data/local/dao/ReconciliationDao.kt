package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.ReconciliationLineEntity
import com.leo.subtrackbh.core.data.local.entity.ReconciliationSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReconciliationDao {
    @Query("SELECT * FROM reconciliation_sessions ORDER BY createdAt DESC")
    fun getSessions(): Flow<List<ReconciliationSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ReconciliationSessionEntity): Long

    @Query("SELECT * FROM reconciliation_lines WHERE sessionId = :sessionId")
    fun getLines(sessionId: Long): Flow<List<ReconciliationLineEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLine(line: ReconciliationLineEntity): Long

    @Update
    suspend fun updateSession(session: ReconciliationSessionEntity): Int

    @Update
    suspend fun updateLine(line: ReconciliationLineEntity): Int
}
