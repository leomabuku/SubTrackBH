package com.leo.subtrackbh.domain.usecase

import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.repository.PlanRepository

class DeletePlanUseCase(private val repository: PlanRepository) {
    suspend operator fun invoke(plan: PlanEntity) = repository.delete(plan)
}
