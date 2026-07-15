package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.MessageTemplateDao
import com.leo.subtrackbh.core.data.local.entity.MessageTemplateEntity
import kotlinx.coroutines.flow.Flow

class TemplateRepository(
    private val messageTemplateDao: MessageTemplateDao
) {
    fun observeTemplates(): Flow<List<MessageTemplateEntity>> = messageTemplateDao.observeAll()

    suspend fun getAllTemplates(): List<MessageTemplateEntity> = messageTemplateDao.getAll()

    suspend fun getByKey(key: String): MessageTemplateEntity? = messageTemplateDao.getByKey(key)

    suspend fun getById(templateId: Long): MessageTemplateEntity? = messageTemplateDao.getById(templateId)

    suspend fun save(template: MessageTemplateEntity): Long {
        return if (template.id == 0L) {
            messageTemplateDao.insert(template)
        } else {
            messageTemplateDao.update(template.copy(updatedAt = System.currentTimeMillis()))
            template.id
        }
    }

    suspend fun importTemplate(template: MessageTemplateEntity): Long =
        messageTemplateDao.insert(template)

    suspend fun deleteById(templateId: Long) = messageTemplateDao.deleteById(templateId)
}
