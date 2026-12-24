package com.hussainn7.equilibrium

import android.app.Application
import android.content.res.Configuration
import com.hussainn7.equilibrium.ai.Accounts
import com.hussainn7.equilibrium.ai.Assistant
import com.hussainn7.equilibrium.ai.AssistantStore
import com.hussainn7.equilibrium.ai.CustomTabBrowser
import com.hussainn7.equilibrium.ai.Endpoints
import com.hussainn7.equilibrium.ai.GeminiNano
import com.hussainn7.equilibrium.ai.SecretStore
import com.hussainn7.equilibrium.ai.UrlConnectionHttp
import com.hussainn7.equilibrium.ai.keystoreKey
import com.hussainn7.equilibrium.data.AppClock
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
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Reads the whole history when it is first used, so widgets that only need the snapshot never touch it. */
    val repository: AppRepository by lazy {
        AppRepository(
            directory = filesDir,
            settingsStore = SettingsStore(File(filesDir, "settings.preferences_pb")),
            health = HealthConnectAccess(this),
            scope = scope,
            scheduleBackgroundSync = { SyncWorker.schedule(this, it) },
            onSnapshot = { WidgetUpdates.request(this) },
            onWipe = { assistant.erase() },
            now = { AppClock.now() },
        )
    }

    val assistant: Assistant by lazy {
        val store = AssistantStore(File(filesDir, "assistant.json"))
        val secrets = SecretStore(File(noBackupFilesDir, "secrets"), ::keystoreKey)
        val http = UrlConnectionHttp()
        val endpoints = Endpoints(mock = BuildConfig.MOCK_AI.ifEmpty { null })
        val accounts = Accounts(secrets, store, http, CustomTabBrowser(this), scope, endpoints)
        Assistant(store, accounts, GeminiNano(), http, scope)
    }

    /** The text in widgets follows the text size of the phone. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        WidgetUpdates.request(this)
    }
}
