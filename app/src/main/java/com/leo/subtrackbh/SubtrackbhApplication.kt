package com.leo.subtrackbh

import android.app.Application
import com.google.firebase.FirebaseApp
import com.leo.subtrackbh.core.data.local.db.DatabaseProvider
import com.leo.subtrackbh.util.NotificationHelper
import com.leo.subtrackbh.workers.WorkerScheduler

class SubTrackApplication : Application() {

    val database by lazy {
        DatabaseProvider.getDatabase(this)
    }

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        NotificationHelper.ensureChannels(this)
        WorkerScheduler.scheduleReminderScan(this)
        WorkerScheduler.schedulePeriodicSync(this)
    }
}
