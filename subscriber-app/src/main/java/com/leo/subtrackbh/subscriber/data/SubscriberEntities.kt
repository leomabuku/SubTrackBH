package com.leo.subtrackbh.subscriber.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "subscriber_accounts",
    indices = [
        Index(value = ["normalizedPhone"], unique = true)
    ]
)
data class SubscriberAccountEntity(
    @PrimaryKey
    val id: Long,
    val fullName: String,
    val normalizedPhone: String,
    val roomLabel: String,
    val planName: String,
    val status: String,
    val balance: Double,
    val nextDueAt: Long?,
    val pinHash: String,
    val mustChangePin: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "subscriber_invoices",
    indices = [
        Index(value = ["subscriberId"]),
        Index(value = ["invoiceNumber"], unique = true)
    ]
)
data class SubscriberInvoiceEntity(
    @PrimaryKey
    val id: Long,
    val invoiceNumber: String,
    val subscriberId: Long,
    val periodStart: Long,
    val periodEnd: Long,
    val netAmount: Double,
    val amountPaid: Double,
    val balance: Double,
    val status: String,
    val issuedAt: Long,
    val dueAt: Long
)

@Entity(
    tableName = "subscriber_receipts",
    indices = [
        Index(value = ["subscriberId"]),
        Index(value = ["receiptNumber"], unique = true)
    ]
)
data class SubscriberReceiptEntity(
    @PrimaryKey
    val id: Long,
    val receiptNumber: String,
    val subscriberId: Long,
    val amount: Double,
    val method: String,
    val receivedAt: Long,
    val balanceAfterPayment: Double,
    val pdfPath: String? = null
)

@Entity(
    tableName = "subscriber_payments",
    indices = [
        Index(value = ["subscriberId"])
    ]
)
data class SubscriberPaymentEntity(
    @PrimaryKey
    val id: Long,
    val subscriberId: Long,
    val amount: Double,
    val method: String,
    val reference: String,
    val paidAt: Long,
    val notes: String = ""
)

@Entity(
    tableName = "subscriber_notifications",
    indices = [
        Index(value = ["subscriberId"]),
        Index(value = ["createdAt"])
    ]
)
data class SubscriberNotificationEntity(
    @PrimaryKey
    val id: Long,
    val subscriberId: Long,
    val title: String,
    val message: String,
    val createdAt: Long
)

@Entity(
    tableName = "subscriber_support_tickets",
    indices = [
        Index(value = ["subscriberId"]),
        Index(value = ["status"])
    ]
)
data class SubscriberSupportTicketEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val subscriberId: Long,
    val category: String,
    val priority: String = "NORMAL",
    val status: String = "OPEN",
    val message: String,
    val adminResponse: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "subscriber_payment_intents",
    indices = [
        Index(value = ["subscriberId"]),
        Index(value = ["checkoutReference"], unique = true)
    ]
)
data class SubscriberPaymentIntentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val subscriberId: Long,
    val invoiceId: Long? = null,
    val amount: Double,
    val currency: String = "ZMW",
    val provider: String = "MANUAL",
    val status: String = "DRAFT",
    val checkoutReference: String,
    val createdAt: Long = System.currentTimeMillis()
)
