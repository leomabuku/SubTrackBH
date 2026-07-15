package com.leo.subtrackbh.core.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlanDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(plan: PlanEntity): Long

    @Update
    suspend fun update(plan: PlanEntity): Int

    @Delete
    suspend fun delete(plan: PlanEntity): Int

    @Query("SELECT * FROM plans ORDER BY name ASC")
    fun observeAll(): Flow<List<PlanEntity>>

    @Query("SELECT * FROM plans ORDER BY name ASC")
    suspend fun getAll(): List<PlanEntity>

    @Query("SELECT * FROM plans WHERE isActive = 1 ORDER BY name ASC")
    fun observeActivePlans(): Flow<List<PlanEntity>>

    @Query("SELECT * FROM plans WHERE id = :planId LIMIT 1")
    suspend fun getById(planId: Long): PlanEntity?

    @Query("SELECT * FROM plans WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): PlanEntity?

    @Query("SELECT * FROM plans WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<PlanEntity>

    @Query("SELECT * FROM plans ORDER BY updatedAt DESC")
    suspend fun getAllForSync(): List<PlanEntity>

    @Query("SELECT * FROM plans WHERE id = :planId LIMIT 1")
    fun observeById(planId: Long): Flow<PlanEntity?>

    @Query("SELECT COUNT(*) FROM plans WHERE isActive = 1")
    fun observeActivePlanCount(): Flow<Int>
}
