package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.AuditLogDao
import com.leo.subtrackbh.core.data.local.entity.AuditActorType
import com.leo.subtrackbh.core.data.local.entity.AuditLogEntity
import kotlinx.coroutines.flow.Flow
import com.leo.subtrackbh.core.util.RecordIds

class AuditLogRepository(private val auditLogDao: AuditLogDao) {
    fun getAllLogs(): Flow<List<AuditLogEntity>> = auditLogDao.getAll()

    suspend fun log(
        actorType: AuditActorType,
        actorId: Long? = null,
        action: String,
        entityType: String,
        entityId: Long,
        oldValueJson: String? = null,
        newValueJson: String? = null,
        reason: String? = null,
        performedBy: String = "Admin",
        deviceInfo: String? = null
    ) {
        val auditLog = AuditLogEntity(
            actorType = actorType,
            actorId = actorId,
            action = action,
            entityType = entityType,
            entityId = entityId,
            oldValueJson = oldValueJson,
            newValueJson = newValueJson,
            reason = reason,
            performedBy = performedBy,
            deviceInfo = deviceInfo,
            remoteId = RecordIds.new("AUDIT")
        )
        auditLogDao.insert(auditLog)
    }
}
