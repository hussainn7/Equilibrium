package com.hussainn7.equilibrium

import android.app.Application
import com.hussainn7.equilibrium.data.AppRepository
import com.hussainn7.equilibrium.data.SettingsStore
import com.hussainn7.equilibrium.data.SyncWorker
import com.hussainn7.equilibrium.data.health.HealthConnectAccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

class EquilibriumApp : Application() {
    lateinit var repository: AppRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = AppRepository(
            directory = filesDir,
            settingsStore = SettingsStore(File(filesDir, "settings.preferences_pb")),
            health = HealthConnectAccess(this),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            scheduleBackgroundSync = { SyncWorker.schedule(this, it) },
        )
    }
}
