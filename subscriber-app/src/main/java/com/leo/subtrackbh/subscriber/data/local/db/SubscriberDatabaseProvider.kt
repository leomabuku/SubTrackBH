package com.leo.subtrackbh.subscriber.data.local.db

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.leo.subtrackbh.subscriber.data.local.db.SubscriberDatabase

object SubscriberDatabaseProvider {
    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE subscribers ADD COLUMN deviceName TEXT")
            db.execSQL("ALTER TABLE subscribers ADD COLUMN macAddress TEXT")
            db.execSQL("ALTER TABLE subscribers ADD COLUMN routerUsername TEXT")
            db.execSQL("ALTER TABLE subscribers ADD COLUMN routerProfile TEXT")
            db.execSQL("ALTER TABLE plans ADD COLUMN downloadSpeedMbps INTEGER")
            db.execSQL("ALTER TABLE plans ADD COLUMN uploadSpeedMbps INTEGER")
            db.execSQL("ALTER TABLE plans ADD COLUMN routerProfileName TEXT")
            db.execSQL("ALTER TABLE payments ADD COLUMN packageId INTEGER")
            db.execSQL("ALTER TABLE payments ADD COLUMN receivedBy TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE payments ADD COLUMN oldExpiryDateMillis INTEGER")
            db.execSQL("ALTER TABLE payments ADD COLUMN newExpiryDateMillis INTEGER")
        }
    }
    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE subscribers ADD COLUMN subscriberEmail TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE subscribers ADD COLUMN inactiveAt INTEGER")
            db.execSQL("ALTER TABLE subscribers ADD COLUMN inactiveReason TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE subscribers ADD COLUMN archivedBy TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE subscribers ADD COLUMN archiveNote TEXT NOT NULL DEFAULT ''")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_subscribers_subscriberEmail ON subscribers (subscriberEmail)")
        }
    }
    @Volatile
    private var INSTANCE: SubscriberDatabase? = null

    fun getDatabase(context: Context): SubscriberDatabase {
        return INSTANCE ?: synchronized(this) {
            val instance = Room.databaseBuilder(
                context.applicationContext,
                SubscriberDatabase::class.java,
                "subscriber_subtrack.db"
            )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()
            INSTANCE = instance
            instance
        }
    }
}
