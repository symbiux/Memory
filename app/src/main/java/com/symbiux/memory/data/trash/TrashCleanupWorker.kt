package com.symbiux.memory.data.trash

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.symbiux.memory.MemoryApplication
import com.symbiux.memory.data.StorageState
import java.util.concurrent.TimeUnit

// Daily offline background worker that permanently deletes Trash items older than 60 days.
class TrashCleanupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? MemoryApplication ?: return Result.success()
        val container = app.container
        container.openStorage()
        val state = container.storageState.value
        if (state is StorageState.Ready) {
            state.trashManager.purgeExpired()
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "memory_trash_daily_cleanup"

        fun scheduleDaily(context: Context) {
            runCatching {
                val request = PeriodicWorkRequestBuilder<TrashCleanupWorker>(1, TimeUnit.DAYS)
                    .build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            }
        }
    }
}
