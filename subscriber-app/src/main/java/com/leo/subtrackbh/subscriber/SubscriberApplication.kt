package com.leo.subtrackbh.subscriber

import android.app.Application
import com.leo.subtrackbh.subscriber.data.local.db.SubscriberDatabaseProvider

class SubscriberApplication : Application() {
    val database by lazy {
        SubscriberDatabaseProvider.getDatabase(this)
    }

    override fun onCreate() {
        super.onCreate()
    }
}
