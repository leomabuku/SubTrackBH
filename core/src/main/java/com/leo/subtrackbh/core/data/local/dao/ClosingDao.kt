package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.DailyClosingEntity
import com.leo.subtrackbh.core.data.local.entity.MonthlyClosingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ClosingDao {
    @Query("SELECT * FROM daily_closings ORDER BY closingDate DESC")
    fun getDailyClosings(): Flow<List<DailyClosingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDaily(closing: DailyClosingEntity): Long

    @Query("SELECT * FROM daily_closings WHERE closingDate = :date LIMIT 1")
    suspend fun getDailyByDate(date: Long): DailyClosingEntity?

    @Query("SELECT * FROM monthly_closings ORDER BY year DESC, month DESC")
    fun getMonthlyClosings(): Flow<List<MonthlyClosingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMonthly(closing: MonthlyClosingEntity): Long

    @Update
    suspend fun updateDaily(closing: DailyClosingEntity): Int

    @Update
    suspend fun updateMonthly(closing: MonthlyClosingEntity): Int
}
