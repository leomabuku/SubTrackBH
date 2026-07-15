package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.RoomDao
import com.leo.subtrackbh.core.data.local.entity.RoomEntity
import kotlinx.coroutines.flow.Flow

class RoomRepository(
    private val roomDao: RoomDao
) {
    fun observeRooms(): Flow<List<RoomEntity>> = roomDao.observeAll()

    fun observeActiveRooms(): Flow<List<RoomEntity>> = roomDao.observeActive()

    suspend fun getAllRooms(): List<RoomEntity> = roomDao.getAll()

    suspend fun addRoom(label: String): Long {
        val normalized = label.trim()
        if (normalized.isBlank()) return -1L
        val existing = roomDao.getByLabel(normalized)
        if (existing != null) {
            if (!existing.isActive) roomDao.restore(existing.id)
            return existing.id
        }
        return roomDao.insert(RoomEntity(label = normalized))
    }

    suspend fun archiveRoom(roomId: Long) = roomDao.archive(roomId)

    suspend fun saveRoom(room: RoomEntity): Long = roomDao.upsert(room)
}
