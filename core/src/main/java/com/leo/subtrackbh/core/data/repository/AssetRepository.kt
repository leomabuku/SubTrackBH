package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.AssetDao
import com.leo.subtrackbh.core.data.local.entity.AssetEntity
import kotlinx.coroutines.flow.Flow

class AssetRepository(private val assetDao: AssetDao) {
    fun getAllAssets(): Flow<List<AssetEntity>> = assetDao.getAll()

    suspend fun getAssetById(id: Long) = assetDao.getById(id)

    suspend fun insertAsset(asset: AssetEntity) = assetDao.insert(asset)

    suspend fun updateAsset(asset: AssetEntity) = assetDao.update(asset)

    suspend fun softDeleteAsset(id: Long) = assetDao.softDelete(id, System.currentTimeMillis())
}
