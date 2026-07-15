package com.leo.subtrackbh.core.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriberDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(subscriber: SubscriberEntity): Long

    @Update
    suspend fun update(subscriber: SubscriberEntity): Int

    @Delete
    suspend fun delete(subscriber: SubscriberEntity): Int

    @Query("SELECT * FROM subscribers ORDER BY fullName ASC")
    fun observeAll(): Flow<List<SubscriberEntity>>

    @Query("SELECT * FROM subscribers ORDER BY fullName ASC")
    suspend fun getAll(): List<SubscriberEntity>

    @Query("SELECT * FROM subscribers WHERE id = :subscriberId LIMIT 1")
    suspend fun getById(subscriberId: Long): SubscriberEntity?

    @Query("SELECT * FROM subscribers WHERE phoneNumber = :phoneNumber LIMIT 1")
    suspend fun getByPhone(phoneNumber: String): SubscriberEntity?

    @Query("SELECT * FROM subscribers WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): SubscriberEntity?

    @Query("SELECT * FROM subscribers WHERE syncStatus != 'SYNCED' OR remoteId IS NULL ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<SubscriberEntity>

    @Query("SELECT * FROM subscribers ORDER BY updatedAt DESC")
    suspend fun getAllForSync(): List<SubscriberEntity>

    @Query("SELECT * FROM subscribers WHERE id = :subscriberId LIMIT 1")
    fun observeById(subscriberId: Long): Flow<SubscriberEntity?>

    @Query("""
        SELECT * FROM subscribers
        WHERE fullName LIKE '%' || :query || '%'
           OR phoneNumber LIKE '%' || :query || '%'
           OR roomLabel LIKE '%' || :query || '%'
        ORDER BY fullName ASC
    """)
    fun search(query: String): Flow<List<SubscriberEntity>>

    @Query("SELECT COUNT(*) FROM subscribers WHERE status = 'ACTIVE'")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM subscribers WHERE status = :status")
    fun observeCountByStatus(status: String): Flow<Int>
}
