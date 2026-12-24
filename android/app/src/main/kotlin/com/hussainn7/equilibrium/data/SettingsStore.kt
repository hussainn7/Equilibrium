package com.hussainn7.equilibrium.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.IOException
import java.time.Instant

/** What the last sync knew. A permission that was added since then calls for the whole history. */
data class SyncMemory(val lastSync: Instant? = null, val permissions: Set<String> = emptySet())

class SettingsStore(file: File) {
    private val store: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { file },
    )

    suspend fun load(): Settings {
        val saved = preferences()
        val defaults = Settings()
        return Settings(
            source = saved.enum(SOURCE, defaults.source),
            onboarded = saved[ONBOARDED] ?: defaults.onboarded,
            age = saved[AGE] ?: defaults.age,
            maxHeartRate = saved[MAX_HEART_RATE],
            sleepNeedMinutes = saved[SLEEP_NEED] ?: defaults.sleepNeedMinutes,
            theme = saved.enum(THEME, defaults.theme),
            hideScores = saved[HIDE_SCORES] ?: defaults.hideScores,
            todayLayout = saved[TODAY_LAYOUT] ?: defaults.todayLayout,
        )
    }

    suspend fun save(settings: Settings) {
        store.edit {
            it[SOURCE] = settings.source.name
            it[ONBOARDED] = settings.onboarded
            it[AGE] = settings.age
            it.setOrRemove(MAX_HEART_RATE, settings.maxHeartRate)
            it[SLEEP_NEED] = settings.sleepNeedMinutes
            it[THEME] = settings.theme.name
            it[HIDE_SCORES] = settings.hideScores
            it[TODAY_LAYOUT] = settings.todayLayout
        }
    }

    suspend fun syncMemory(): SyncMemory {
        val saved = preferences()
        return SyncMemory(saved[LAST_SYNC]?.let(Instant::ofEpochMilli), saved[SYNCED_PERMISSIONS].orEmpty())
    }

    suspend fun remember(memory: SyncMemory) {
        store.edit {
            it.setOrRemove(LAST_SYNC, memory.lastSync?.toEpochMilli())
            it[SYNCED_PERMISSIONS] = memory.permissions
        }
    }

    suspend fun clear() {
        store.edit { it.clear() }
    }

    private suspend fun preferences(): Preferences =
        store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.first()

    private inline fun <reified T : Enum<T>> Preferences.enum(key: Preferences.Key<String>, default: T): T =
        enumValues<T>().firstOrNull { it.name == this[key] } ?: default

    private fun <T : Any> MutablePreferences.setOrRemove(key: Preferences.Key<T>, value: T?) {
        if (value == null) remove(key) else set(key, value)
    }

    private companion object {
        val SOURCE = stringPreferencesKey("source")
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val AGE = intPreferencesKey("age")
        val MAX_HEART_RATE = intPreferencesKey("maxHeartRate")
        val SLEEP_NEED = doublePreferencesKey("sleepNeedMinutes")
        val THEME = stringPreferencesKey("theme")
        val HIDE_SCORES = booleanPreferencesKey("hideScores")
        val TODAY_LAYOUT = stringPreferencesKey("todayLayout")
        val LAST_SYNC = longPreferencesKey("lastSync")
        val SYNCED_PERMISSIONS = stringSetPreferencesKey("syncedPermissions")
    }
}
