package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.RecordReconciliationBatchEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordReconciliationBatchDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(batch: RecordReconciliationBatchEntity)
    @Update suspend fun update(batch: RecordReconciliationBatchEntity)
    @Query("SELECT * FROM record_reconciliation_batches WHERE subscriberId = :subscriberId ORDER BY createdAt DESC")
    fun observeBySubscriber(subscriberId: Long): Flow<List<RecordReconciliationBatchEntity>>
    @Query("SELECT * FROM record_reconciliation_batches WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RecordReconciliationBatchEntity?
}
