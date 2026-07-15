package com.leo.subtrackbh.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.leo.subtrackbh.SubTrackApplication
import com.leo.subtrackbh.data.sync.SyncRepository
import androidx.work.workDataOf

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as SubTrackApplication
        val result = SyncRepository(
            database = app.database
        ).syncNow()
        return when {
            result.success -> Result.success(workDataOf("pushed" to result.pushed, "pulled" to result.pulled))
            runAttemptCount < 3 -> Result.retry()
            else -> Result.failure(workDataOf("error" to (result.errorMessage ?: "Firebase sync failed")))
        }
    }
}
