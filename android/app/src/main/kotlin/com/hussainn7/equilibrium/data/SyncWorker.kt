package com.hussainn7.equilibrium.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hussainn7.equilibrium.EquilibriumApp
import com.hussainn7.equilibrium.widget.WidgetUpdates
import java.util.concurrent.TimeUnit

/** Keeps scores and widgets current while the app is closed. */
class SyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        (applicationContext as EquilibriumApp).repository.sync().join()
        WidgetUpdates.finish()
        return Result.success()
    }

    companion object {
        private const val NAME = "sync"

        /** Reading in the background needs its own permission, so this is off until that is given. */
        fun schedule(context: Context, enabled: Boolean) {
            val manager = WorkManager.getInstance(context)
            if (!enabled) {
                manager.cancelUniqueWork(NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<SyncWorker>(1, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .build()
            manager.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
