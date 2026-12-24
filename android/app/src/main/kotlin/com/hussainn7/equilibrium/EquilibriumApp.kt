package com.hussainn7.equilibrium

import android.app.Application
import android.content.res.Configuration
import com.hussainn7.equilibrium.data.AppRepository
import com.hussainn7.equilibrium.data.SettingsStore
import com.hussainn7.equilibrium.data.SyncWorker
import com.hussainn7.equilibrium.data.health.HealthConnectAccess
import com.hussainn7.equilibrium.widget.WidgetUpdates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

class EquilibriumApp : Application() {
    /** Reads the whole history when it is first used, so widgets that only need the snapshot never touch it. */
    val repository: AppRepository by lazy {
        AppRepository(
            directory = filesDir,
            settingsStore = SettingsStore(File(filesDir, "settings.preferences_pb")),
            health = HealthConnectAccess(this),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            scheduleBackgroundSync = { SyncWorker.schedule(this, it) },
            onSnapshot = { WidgetUpdates.request(this) },
        )
    }

    /** The text in widgets follows the text size of the phone. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        WidgetUpdates.request(this)
    }
}
