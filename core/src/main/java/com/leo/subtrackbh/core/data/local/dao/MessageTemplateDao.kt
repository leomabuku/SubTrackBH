package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.MessageTemplateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageTemplateDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(template: MessageTemplateEntity): Long

    @Update
    suspend fun update(template: MessageTemplateEntity): Int

    @Delete
    suspend fun delete(template: MessageTemplateEntity): Int

    @Query("SELECT * FROM message_templates ORDER BY title ASC")
    fun observeAll(): Flow<List<MessageTemplateEntity>>

    @Query("SELECT * FROM message_templates ORDER BY title ASC")
    suspend fun getAll(): List<MessageTemplateEntity>

    @Query("SELECT * FROM message_templates WHERE `key` = :key LIMIT 1")
    suspend fun getByKey(key: String): MessageTemplateEntity?

    @Query("SELECT * FROM message_templates WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<MessageTemplateEntity>

    @Query("SELECT * FROM message_templates ORDER BY updatedAt DESC")
    suspend fun getAllForSync(): List<MessageTemplateEntity>

    @Query("SELECT * FROM message_templates WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MessageTemplateEntity?

    @Query("SELECT * FROM message_templates WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): MessageTemplateEntity?

    @Query("DELETE FROM message_templates WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
