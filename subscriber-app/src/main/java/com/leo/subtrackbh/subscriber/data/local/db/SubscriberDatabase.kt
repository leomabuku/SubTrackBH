package com.leo.subtrackbh.subscriber.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.leo.subtrackbh.core.data.local.converter.Converters
import com.leo.subtrackbh.core.data.local.dao.*
import com.leo.subtrackbh.core.data.local.entity.*

@Database(
    entities = [
        SubscriberEntity::class,
        PlanEntity::class,
        PaymentEntity::class,
        SubscriptionWindowEntity::class,
        InvoiceEntity::class,
        ReceiptEntity::class,
        SupportTicketEntity::class,
        AppNotificationEntity::class,
        AppSettingEntity::class
    ],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class SubscriberDatabase : RoomDatabase() {
    abstract fun subscriberDao(): SubscriberDao
    abstract fun planDao(): PlanDao
    abstract fun paymentDao(): PaymentDao
    abstract fun subscriptionWindowDao(): SubscriptionWindowDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun receiptDao(): ReceiptDao
    abstract fun supportTicketDao(): SupportTicketDao
    abstract fun appNotificationDao(): AppNotificationDao
    abstract fun appSettingDao(): AppSettingDao
}
