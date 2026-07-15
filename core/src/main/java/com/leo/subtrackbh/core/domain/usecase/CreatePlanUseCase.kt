package com.leo.subtrackbh.core.domain.usecase

import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.repository.PlanRepository

class CreatePlanUseCase(private val repository: PlanRepository) {
    suspend operator fun invoke(plan: PlanEntity): Long = repository.insert(plan)
}
