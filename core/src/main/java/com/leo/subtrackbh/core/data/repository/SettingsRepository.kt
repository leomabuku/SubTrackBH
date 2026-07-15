package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.AppSettingDao
import com.leo.subtrackbh.core.data.local.entity.AppSettingEntity
import com.leo.subtrackbh.core.security.pin.PinHasher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map

class SettingsRepository(
    private val appSettingDao: AppSettingDao
) {
    suspend fun getSetting(key: String): String? = appSettingDao.getByKey(key)?.value

    fun observeSetting(key: String): Flow<AppSettingEntity?> = appSettingDao.observeByKey(key)

    fun observeValue(key: String): Flow<String?> = appSettingDao.observeByKey(key).map { it?.value }

    suspend fun saveSetting(key: String, value: String) {
        appSettingDao.insert(AppSettingEntity(key, value))
    }

    suspend fun putValue(key: String, value: String) {
        saveSetting(key, value)
    }

    suspend fun hasPin(key: String): Boolean = getSetting(key) != null

    suspend fun verifyPin(key: String, pin: String): Boolean {
        val hash = getSetting(key) ?: return false
        return PinHasher.verify(pin, hash)
    }

    suspend fun savePin(key: String, pin: String) {
        saveSetting(key, PinHasher.hash(pin))
    }
}
