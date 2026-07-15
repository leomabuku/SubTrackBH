package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.AppNotificationDao
import com.leo.subtrackbh.core.data.local.entity.AppNotificationEntity
import kotlinx.coroutines.flow.Flow

class AppNotificationRepository(
    private val dao: AppNotificationDao
) {
    fun observeAdminNotifications(): Flow<List<AppNotificationEntity>> =
        dao.observeByRole("ADMIN")

    fun observeSubscriberNotifications(subscriberId: Long): Flow<List<AppNotificationEntity>> =
        dao.observeBySubscriber(subscriberId)

    suspend fun getAllNotifications(): List<AppNotificationEntity> = dao.getAll()

    suspend fun getUnreadAdmin(): List<AppNotificationEntity> = dao.getUnreadAdmin()

    suspend fun insert(notification: AppNotificationEntity): Long =
        dao.insert(notification)
}
