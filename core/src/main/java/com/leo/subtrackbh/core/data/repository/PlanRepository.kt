package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.PlanDao
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import kotlinx.coroutines.flow.Flow
import com.leo.subtrackbh.core.data.local.entity.SyncState
import com.leo.subtrackbh.core.util.RecordIds

class PlanRepository(
    private val planDao: PlanDao
) {
    fun observeActivePlans(): Flow<List<PlanEntity>> = planDao.observeActivePlans()

    fun observeAllPlans(): Flow<List<PlanEntity>> = planDao.observeAll()

    suspend fun getAllPlans(): List<PlanEntity> = planDao.getAll()

    fun observePlan(planId: Long): Flow<PlanEntity?> = planDao.observeById(planId)

    suspend fun insert(plan: PlanEntity): Long = planDao.insert(
        plan.copy(remoteId = plan.remoteId ?: RecordIds.new("PLAN"))
    )

    suspend fun update(plan: PlanEntity) = planDao.update(
        plan.copy(
            remoteId = plan.remoteId ?: RecordIds.new("PLAN"),
            syncStatus = SyncState.PENDING_SYNC,
            updatedAt = System.currentTimeMillis()
        )
    )

    /** Plans are archived so historical subscription snapshots remain explainable. */
    suspend fun delete(plan: PlanEntity) = planDao.update(
        plan.copy(isActive = false, syncStatus = SyncState.PENDING_SYNC, updatedAt = System.currentTimeMillis())
    )

    suspend fun getById(planId: Long): PlanEntity? = planDao.getById(planId)
}
