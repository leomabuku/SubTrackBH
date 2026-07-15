package com.leo.subtrackbh.core.data.repository

import androidx.room.Transaction
import com.leo.subtrackbh.core.data.local.dao.ExpenseDao
import com.leo.subtrackbh.core.data.local.entity.ExpenseEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentMethod
import com.leo.subtrackbh.core.data.local.entity.AccountingTransactionType
import kotlinx.coroutines.flow.Flow

class ExpenseRepository(
    private val expenseDao: ExpenseDao,
    private val accountingRepository: AccountingRepository,
    private val numberRepository: DocumentNumberRepository
) {
    fun observeAllExpenses(): Flow<List<ExpenseEntity>> = expenseDao.observeAll()

    suspend fun getAllExpenses(): List<ExpenseEntity> = expenseDao.getAll()

    fun observeTotalExpenses(): Flow<Double> = expenseDao.observeTotalExpenses()

    @Transaction
    suspend fun processNewExpense(expense: ExpenseEntity): Long {
        val expenseNumber = numberRepository.nextExpenseNumber()
        val id = expenseDao.insert(expense.copy(expenseNumber = expenseNumber))
        
        // 1. Determine accounts
        val creditAccountCode = when (expense.paymentMethod) {
            PaymentMethod.CASH -> AccountingRepository.AC_CASH
            PaymentMethod.BANK_TRANSFER -> AccountingRepository.AC_BANK
            else -> AccountingRepository.AC_MOBILE_MONEY
        }
        
        val debitAccountCode = when (expense.category.name) {
            "INTERNET_BILL" -> AccountingRepository.AC_STARLINK_EXPENSE
            "ROUTER", "CABLE" -> AccountingRepository.AC_HARDWARE_EXPENSE
            "MAINTENANCE" -> AccountingRepository.AC_MAINTENANCE_EXPENSE
            "TRANSPORT" -> AccountingRepository.AC_TRANSPORT_EXPENSE
            "POWER" -> AccountingRepository.AC_POWER_EXPENSE
            else -> AccountingRepository.AC_OTHER_REVENUE // Fallback
        }

        // 2. Record Journal Entry
        // Debit Expense Account
        // Credit Cash/Mobile Money/Bank
        accountingRepository.recordTransaction(
            type = AccountingTransactionType.EXPENSE,
            amount = expense.amount,
            debitAccountCode = debitAccountCode,
            creditAccountCode = creditAccountCode,
            description = "Expense: ${expense.title}. Ref: ${expenseNumber}",
            expenseId = id
        )
        
        return id
    }

    suspend fun insert(expense: ExpenseEntity): Long = expenseDao.insert(expense)

    suspend fun getExpensesBetween(startMillis: Long, endMillis: Long): Double =
        expenseDao.getExpensesBetween(startMillis, endMillis)

    @Transaction
    suspend fun reverseExpense(expenseId: Long, reason: String) {
        // Implementation for reversing expense
        // Fetch expense, mark voided, create reversing transaction
    }
}
