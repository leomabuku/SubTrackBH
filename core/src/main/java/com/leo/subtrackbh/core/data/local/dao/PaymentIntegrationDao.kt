package com.leo.subtrackbh.core.data.local.dao

import androidx.room.*
import com.leo.subtrackbh.core.data.local.entity.PaymentIntentEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentProviderTransactionEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentWebhookLogEntity
import com.leo.subtrackbh.core.data.local.entity.SettlementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentIntegrationDao {
    @Query("SELECT * FROM payment_intents ORDER BY createdAt DESC")
    fun getAllIntents(): Flow<List<PaymentIntentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIntent(intent: PaymentIntentEntity): Long

    @Update
    suspend fun updateIntent(intent: PaymentIntentEntity): Int

    @Query("SELECT * FROM payment_intents WHERE id = :id")
    suspend fun getIntentById(id: Long): PaymentIntentEntity?

    @Query("SELECT * FROM payment_provider_transactions WHERE paymentIntentId = :intentId")
    fun getTransactionsByIntent(intentId: Long): Flow<List<PaymentProviderTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProviderTransaction(tx: PaymentProviderTransactionEntity): Long

    @Query("SELECT * FROM payment_webhook_logs ORDER BY createdAt DESC")
    fun getWebhookLogs(): Flow<List<PaymentWebhookLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWebhookLog(log: PaymentWebhookLogEntity): Long

    @Query("SELECT * FROM settlements ORDER BY settlementDate DESC")
    fun getSettlements(): Flow<List<SettlementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSettlement(settlement: SettlementEntity): Long
}
