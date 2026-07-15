package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.ReconciliationDao
import com.leo.subtrackbh.core.data.local.entity.ReconciliationLineEntity
import com.leo.subtrackbh.core.data.local.entity.ReconciliationSessionEntity
import kotlinx.coroutines.flow.Flow

class ReconciliationRepository(private val reconciliationDao: ReconciliationDao) {
    fun getSessions(): Flow<List<ReconciliationSessionEntity>> = reconciliationDao.getSessions()

    fun getLines(sessionId: Long): Flow<List<ReconciliationLineEntity>> = reconciliationDao.getLines(sessionId)

    suspend fun createSession(session: ReconciliationSessionEntity): Long = reconciliationDao.insertSession(session)

    suspend fun addLine(line: ReconciliationLineEntity) = reconciliationDao.insertLine(line)
}
