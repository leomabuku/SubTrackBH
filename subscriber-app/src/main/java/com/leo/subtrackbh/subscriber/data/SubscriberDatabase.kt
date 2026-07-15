package com.leo.subtrackbh.subscriber.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SubscriberAccountEntity::class,
        SubscriberInvoiceEntity::class,
        SubscriberReceiptEntity::class,
        SubscriberPaymentEntity::class,
        SubscriberNotificationEntity::class,
        SubscriberSupportTicketEntity::class,
        SubscriberPaymentIntentEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class SubscriberDatabase : RoomDatabase() {
    abstract fun subscriberDao(): SubscriberDao
}

object SubscriberDatabaseProvider {
    @Volatile
    private var INSTANCE: SubscriberDatabase? = null

    fun getDatabase(context: Context): SubscriberDatabase =
        INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                SubscriberDatabase::class.java,
                "subtrack_bh_subscriber.db"
            ).build().also { INSTANCE = it }
        }
}
