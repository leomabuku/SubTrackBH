package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.ClosingDao
import com.leo.subtrackbh.core.data.local.dao.PaymentDao
import com.leo.subtrackbh.core.data.local.dao.ExpenseDao
import com.leo.subtrackbh.core.data.local.entity.DailyClosingEntity
import com.leo.subtrackbh.core.data.local.entity.MonthlyClosingEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentMethod
import com.leo.subtrackbh.core.data.local.entity.ClosingStatus
import kotlinx.coroutines.flow.Flow

class ClosingRepository(
    private val closingDao: ClosingDao,
    private val paymentDao: PaymentDao,
    private val expenseDao: ExpenseDao
) {
    fun getDailyClosings(): Flow<List<DailyClosingEntity>> = closingDao.getDailyClosings()
    
    fun getMonthlyClosings(): Flow<List<MonthlyClosingEntity>> = closingDao.getMonthlyClosings()

    suspend fun getDailySummary(dateMillis: Long): DailyClosingEntity {
        val startOfDay = dateMillis // Assume start of day is passed
        val endOfDay = startOfDay + 86400000L - 1
        
        val payments = paymentDao.getAll().filter { it.paidAt in startOfDay..endOfDay && !it.isVoided }
        val expenses = expenseDao.getAll().filter { it.spentAt in startOfDay..endOfDay && !it.isVoided }
        
        val cashReceived = payments.filter { it.method == PaymentMethod.CASH }.sumOf { it.amount }
        val mobileMoneyReceived = payments.filter { it.method != PaymentMethod.CASH && it.method != PaymentMethod.BANK_TRANSFER }.sumOf { it.amount }
        val bankReceived = payments.filter { it.method == PaymentMethod.BANK_TRANSFER }.sumOf { it.amount }
        val expensesPaid = expenses.sumOf { it.amount }
        
        val previousClosing = closingDao.getDailyByDate(startOfDay - 86400000L)
        val openingCash = previousClosing?.actualClosingBalance ?: 0.0
        
        val expectedClosing = openingCash + cashReceived - expensesPaid // Simplified: only cash affects closing balance if it's physical cash closing
        
        return DailyClosingEntity(
            closingDate = startOfDay,
            openingCash = openingCash,
            cashReceived = cashReceived,
            mobileMoneyReceived = mobileMoneyReceived,
            bankReceived = bankReceived,
            expensesPaid = expensesPaid,
            expectedClosingBalance = expectedClosing,
            actualClosingBalance = expectedClosing, // Default
            difference = 0.0,
            status = ClosingStatus.OPEN
        )
    }

    suspend fun saveDailyClosing(closing: DailyClosingEntity) = closingDao.insertDaily(closing)
    
    suspend fun saveMonthlyClosing(closing: MonthlyClosingEntity) = closingDao.insertMonthly(closing)
}
