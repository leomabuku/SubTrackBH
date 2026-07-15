package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.ReminderLogDao
import com.leo.subtrackbh.core.data.local.entity.ReminderLogEntity
import kotlinx.coroutines.flow.Flow

class ReminderRepository(
    private val reminderLogDao: ReminderLogDao
) {
    fun observeAllReminderLogs(): Flow<List<ReminderLogEntity>> = reminderLogDao.observeAll()

    suspend fun getAllReminderLogs(): List<ReminderLogEntity> = reminderLogDao.getAll()

    fun observeReminderLogsBySubscriber(subscriberId: Long): Flow<List<ReminderLogEntity>> =
        reminderLogDao.observeBySubscriber(subscriberId)

    fun observePendingCount(): Flow<Int> = reminderLogDao.observePendingCount()

    suspend fun insert(reminderLog: ReminderLogEntity): Long = reminderLogDao.insert(reminderLog)

    suspend fun update(reminderLog: ReminderLogEntity) = reminderLogDao.update(reminderLog)
}
