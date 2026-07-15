package com.leo.subtrackbh.domain.usecase

import com.leo.subtrackbh.core.data.local.entity.ReminderLogEntity
import com.leo.subtrackbh.core.data.repository.ReminderRepository

class SendReminderUseCase(private val repository: ReminderRepository) {
    suspend operator fun invoke(reminderLog: ReminderLogEntity): Long = repository.insert(reminderLog)
}
