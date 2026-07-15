package com.leo.subtrackbh.domain.usecase

import com.leo.subtrackbh.domain.model.DashboardSummary

class GetDashboardSummaryUseCase {
    operator fun invoke(summary: DashboardSummary): DashboardSummary = summary
}
