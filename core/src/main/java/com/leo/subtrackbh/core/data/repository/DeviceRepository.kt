package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.DeviceRecordDao
import com.leo.subtrackbh.core.data.local.entity.DeviceRecordEntity
import kotlinx.coroutines.flow.Flow

class DeviceRepository(
    private val deviceRecordDao: DeviceRecordDao
) {
    fun observeDevicesBySubscriber(subscriberId: Long): Flow<List<DeviceRecordEntity>> =
        deviceRecordDao.observeBySubscriber(subscriberId)

    fun observeAllDevices(): Flow<List<DeviceRecordEntity>> = deviceRecordDao.observeAll()

    suspend fun getAllDevices(): List<DeviceRecordEntity> = deviceRecordDao.getAll()

    suspend fun insert(deviceRecord: DeviceRecordEntity): Long =
        deviceRecordDao.insert(deviceRecord)

    suspend fun update(deviceRecord: DeviceRecordEntity) =
        deviceRecordDao.update(deviceRecord)

    suspend fun deleteById(deviceId: Long) =
        deviceRecordDao.deleteById(deviceId)
}
