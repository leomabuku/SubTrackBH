package com.leo.subtrackbh.subscriber.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriberDao {
    @Query("SELECT * FROM subscriber_accounts WHERE normalizedPhone = :phone LIMIT 1")
    suspend fun accountByPhone(phone: String): SubscriberAccountEntity?

    @Query("SELECT * FROM subscriber_accounts WHERE id = :id LIMIT 1")
    fun observeAccount(id: Long): Flow<SubscriberAccountEntity?>

    @Query("SELECT * FROM subscriber_accounts WHERE id = :id LIMIT 1")
    suspend fun accountById(id: Long): SubscriberAccountEntity?

    @Update
    suspend fun updateAccount(account: SubscriberAccountEntity): Int

    @Query("SELECT * FROM subscriber_invoices WHERE subscriberId = :subscriberId ORDER BY issuedAt DESC")
    fun observeInvoices(subscriberId: Long): Flow<List<SubscriberInvoiceEntity>>

    @Query("SELECT * FROM subscriber_receipts WHERE subscriberId = :subscriberId ORDER BY receivedAt DESC")
    fun observeReceipts(subscriberId: Long): Flow<List<SubscriberReceiptEntity>>

    @Query("SELECT * FROM subscriber_payments WHERE subscriberId = :subscriberId ORDER BY paidAt DESC")
    fun observePayments(subscriberId: Long): Flow<List<SubscriberPaymentEntity>>

    @Query("SELECT * FROM subscriber_notifications WHERE subscriberId = :subscriberId ORDER BY createdAt DESC")
    fun observeNotifications(subscriberId: Long): Flow<List<SubscriberNotificationEntity>>

    @Query("SELECT * FROM subscriber_support_tickets WHERE subscriberId = :subscriberId ORDER BY createdAt DESC")
    fun observeTickets(subscriberId: Long): Flow<List<SubscriberSupportTicketEntity>>

    @Query("SELECT * FROM subscriber_payment_intents WHERE subscriberId = :subscriberId ORDER BY createdAt DESC")
    fun observePaymentIntents(subscriberId: Long): Flow<List<SubscriberPaymentIntentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTicket(ticket: SubscriberSupportTicketEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaymentIntent(intent: SubscriberPaymentIntentEntity): Long
}
