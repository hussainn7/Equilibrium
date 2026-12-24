package com.hussainn7.equilibrium.data

import com.hussainn7.equilibrium.core.data.DayStore
import com.hussainn7.equilibrium.core.data.DemoData
import com.hussainn7.equilibrium.core.data.EquilibriumJson
import com.hussainn7.equilibrium.core.data.Export
import com.hussainn7.equilibrium.core.data.Snapshot
import com.hussainn7.equilibrium.core.data.SyncEngine
import com.hussainn7.equilibrium.core.data.SyncWindow
import com.hussainn7.equilibrium.core.engine.Analyzer
import com.hussainn7.equilibrium.core.engine.Brief
import com.hussainn7.equilibrium.core.engine.BriefEngine
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.JournalEntry
import com.hussainn7.equilibrium.data.health.HealthAccess
import com.hussainn7.equilibrium.data.health.HealthStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.io.File
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * The single source of truth for screens, widgets and background work. Holds the days,
 * the scores made from them and the state of syncing.
 *
 * Actions return at once and keep running when the screen that started them is gone.
 * Join the returned job to wait for one. Problems arrive in [problem], never as exceptions.
 */
class AppRepository(
    private val directory: File,
    private val settingsStore: SettingsStore,
    val health: HealthAccess,
    /** Needs a supervisor job and a background dispatcher. */
    private val scope: CoroutineScope,
    private val scheduleBackgroundSync: (Boolean) -> Unit,
    /** Called after every change to the snapshot, for the widgets. */
    private val onSnapshot: () -> Unit = {},
    /** Forgets what is stored outside of the repository. */
    private val onWipe: suspend () -> Unit = {},
    private val now: () -> Instant = Instant::now,
) {
    private val store = DayStore(File(directory, "health"))

    private val _isLoading = MutableStateFlow(true)
    private val _settings = MutableStateFlow(Settings())
    private val _days = MutableStateFlow(emptyMap<String, DayRecord>())
    private val _summaries = MutableStateFlow(emptyMap<String, DaySummary>())
    private val _journal = MutableStateFlow(emptyMap<String, JournalEntry>())
    private val _sync = MutableStateFlow(SyncState())
    private val _problem = MutableStateFlow<AppProblem?>(null)
    private val _today = MutableStateFlow(DayKey.of(now()))

    /** True until everything stored on the phone has been read. */
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    val settings: StateFlow<Settings> = _settings.asStateFlow()
    val days: StateFlow<Map<String, DayRecord>> = _days.asStateFlow()
    val summaries: StateFlow<Map<String, DaySummary>> = _summaries.asStateFlow()
    val journal: StateFlow<Map<String, JournalEntry>> = _journal.asStateFlow()
    val sync: StateFlow<SyncState> = _sync.asStateFlow()
    val problem: StateFlow<AppProblem?> = _problem.asStateFlow()

    /** Changes when [refresh] runs on a new day. */
    val today: StateFlow<String> = _today.asStateFlow()

    /** Held for every change to days, journal or settings. A sync holds it only to store its result. */
    private val lock = Mutex()
    private var syncJob: Job? = null
    private val loading = scope.launch {
        _settings.value = settingsStore.load()
        _sync.value = SyncState(lastSync = settingsStore.syncMemory().lastSync)
        if (_settings.value.isDemo) showDemo() else showStored()
        _isLoading.value = false
    }

    // Reading

    /** The words for any day, or null when nothing is known about it. */
    fun brief(key: String): Brief? = summaries.value[key]?.let {
        val time = now().atZone(ZoneId.systemDefault())
        BriefEngine.brief(it, isToday = key == time.toLocalDate().toString(), time.hour, _settings.value.hideScores)
    }

    // Actions

    /** Fills the app with a made-up person. Real days and journal stay on disk untouched. */
    fun startDemo(): Job = change {
        use(DataSource.DEMO)
        showDemo()
    }

    /**
     * Switches to Health Connect and reads the whole history. Call it once the person
     * has answered the permission request, whatever the answer was.
     */
    fun connect(): Job = scope.launch {
        change {
            if (_settings.value.isDemo) showStored()
            use(DataSource.HEALTH_CONNECT)
            settingsStore.remember(settingsStore.syncMemory().copy(permissions = emptySet()))
        }.join()
        sync().join()
        if (_problem.value == null && _days.value.isEmpty()) {
            _problem.value = AppProblem(
                "Nothing found in Health Connect yet. In the Google Health app, open Connections, then Partner apps, " +
                    "and turn on Health Connect.",
                AppProblem.Fix.OPEN_HEALTH_CONNECT,
            )
        }
    }

    /** Stops reading, or ends the demo. What was stored stays. */
    fun disconnect(): Job = change {
        use(DataSource.NONE)
        scheduleBackgroundSync(false)
        showStored()
    }

    /** Fetches what can have changed. Does nothing in the demo; joins a sync that is already running. */
    @Synchronized
    fun sync(): Job = syncJob?.takeIf { it.isActive } ?: scope.launch {
        loading.join()
        if (_settings.value.isConnected) runSync()
    }.also { syncJob = it }

    /**
     * Call when the app comes to the front. Moves on to a new day, and syncs if the last time
     * was a while ago or Health Connect now shares something else.
     */
    fun refresh(): Job = scope.launch {
        loading.join()
        val current = DayKey.of(now())
        if (current != _today.value) {
            _today.value = current
            lock.withLock { if (_settings.value.isDemo) showDemo() else writeSnapshot() }
        }
        val last = _sync.value.lastSync
        if (last == null || Duration.between(last, now()) > STALE_AFTER || accessChanged()) sync().join()
    }

    fun saveJournal(entry: JournalEntry): Job = changeJournal { it + (entry.date to entry) }

    /** Back to "not answered". A day marked "nothing" counts in comparisons, this one doesn't. */
    fun clearJournal(date: String): Job = changeJournal { it - date }

    /** For changes in quick succession, such as taps while typing: each one builds on the last. Null clears the day. */
    fun editJournal(date: String, change: (JournalEntry?) -> JournalEntry?): Job = changeJournal { journal ->
        change(journal[date])?.let { journal + (date to it) } ?: (journal - date)
    }

    private fun changeJournal(change: (Map<String, JournalEntry>) -> Map<String, JournalEntry>): Job = scope.launch {
        loading.join()
        guarded {
            lock.withLock {
                _journal.update(change)
                if (!_settings.value.isDemo) store.saveJournal(_journal.value)
            }
        }
    }

    /** The source is left alone; it changes through [startDemo], [connect] and [disconnect]. */
    fun updateSettings(change: (Settings) -> Settings): Job = scope.launch {
        loading.join()
        guarded {
            lock.withLock {
                val old = _settings.value
                val new = change(old).copy(source = old.source)
                settingsStore.save(new)
                _settings.value = new
                if (new.analysis != old.analysis) analyze() else if (new.hideScores != old.hideScores) writeSnapshot()
            }
        }
    }

    fun dismissProblem() {
        _problem.value = null
    }

    suspend fun exportJson(): String = withContext(Dispatchers.Default) {
        EquilibriumJson.encodeToString(Export(days = _days.value, journal = _journal.value))
    }

    /** Adds an exported file to what is on the phone. The result is what was in it, or null when nothing could be added. */
    fun importJson(text: String): Deferred<Export?> = scope.async {
        var added: Export? = null
        change { added = add(text) }.join()
        added
    }

    private suspend fun add(text: String): Export? {
        val file = try {
            EquilibriumJson.decodeFromString<Export>(text).checked()
        } catch (_: IllegalArgumentException) { // Includes SerializationException.
            _problem.value = AppProblem("This file isn’t an Equilibrium export.")
            return null
        }
        if (_settings.value.isDemo) {
            use(DataSource.NONE)
            showStored()
        }
        val merged = file.mergedInto(_days.value, _journal.value)
        store.saveDays(merged.days, config = _settings.value.analysis.load)
        store.saveJournal(merged.journal)
        _journal.value = merged.journal
        show(merged.days)
        return file
    }

    /** Removes everything the app has stored on this phone. */
    fun wipe(): Job = change {
        scheduleBackgroundSync(false)
        store.wipe()
        settingsStore.clear()
        _settings.value = Settings()
        _sync.value = SyncState()
        _journal.value = emptyMap()
        show(emptyMap())
        onWipe()
    }

    // Changing

    /** Runs a change that a sync must not overwrite with days it read earlier. */
    private fun change(block: suspend () -> Unit): Job = scope.launch {
        loading.join()
        synchronized(this@AppRepository) { syncJob }?.cancelAndJoin()
        _problem.value = null
        guarded { lock.withLock { block() } }
    }

    private suspend fun guarded(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: IOException) {
            _problem.value = AppProblem("Couldn’t save your data: ${e.message}")
        }
    }

    private suspend fun use(source: DataSource) {
        val settings = _settings.value.copy(source = source)
        settingsStore.save(settings)
        _settings.value = settings
    }

    private suspend fun showDemo() {
        val demo = withContext(Dispatchers.Default) { DemoData.generate(now = now()) }
        _journal.value = demo.journal
        show(demo.days)
    }

    private suspend fun showStored() {
        _journal.value = store.loadJournal()
        show(store.loadDays())
    }

    private suspend fun show(days: Map<String, DayRecord>) {
        _days.value = days
        analyze()
    }

    private suspend fun analyze() {
        val config = _settings.value.analysis
        _summaries.value = withContext(Dispatchers.Default) { Analyzer.run(_days.value, config) }
        writeSnapshot()
    }

    /** Widgets keep showing the last good day until today has something to show. */
    private suspend fun writeSnapshot() = withContext(Dispatchers.IO) {
        val summaries = _summaries.value
        val key = DayKey.of(now()).takeIf { it in summaries } ?: summaries.keys.maxOrNull()
        val snapshot = key?.let { brief(it) }?.let { brief ->
            Snapshot.of(summaries, key, brief, _settings.value.isDemo, _sync.value.lastSync ?: now(), _settings.value.hideScores)
        }
        if (snapshot != null) snapshot.write(directory) else File(directory, Snapshot.FILE_NAME).delete()
        onSnapshot()
    }

    // Syncing

    private suspend fun runSync() {
        try {
            val granted = grantedOrProblem() ?: return
            _sync.update { it.copy(isSyncing = true, progress = null) }
            fetch(granted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            _problem.value = AppProblem("Couldn’t save your data: ${e.message}")
        } catch (e: Exception) {
            _problem.value = AppProblem("Health Connect didn’t answer: ${e.message}")
        } finally {
            _sync.update { it.copy(isSyncing = false, progress = null) }
        }
    }

    private suspend fun grantedOrProblem(): Set<String>? {
        _problem.value = when (health.status) {
            HealthStatus.MISSING ->
                AppProblem("Health Connect isn’t installed on this phone.", AppProblem.Fix.INSTALL_HEALTH_CONNECT)
            HealthStatus.NEEDS_UPDATE ->
                AppProblem("Health Connect needs an update first.", AppProblem.Fix.INSTALL_HEALTH_CONNECT)
            HealthStatus.AVAILABLE -> {
                val granted = health.granted()
                val wanted = health.permissions
                val shares = granted.any { it in wanted.data }
                scheduleBackgroundSync(shares && granted.any { it in wanted.background })
                if (shares) return granted
                AppProblem("Nothing is shared with Equilibrium yet.", AppProblem.Fix.OPEN_HEALTH_CONNECT)
            }
        }
        return null
    }

    /** People can change what is shared in Health Connect itself, without the app hearing of it. */
    private suspend fun accessChanged(): Boolean {
        if (!_settings.value.isConnected || health.status != HealthStatus.AVAILABLE) return false
        return try {
            health.granted() != settingsStore.syncMemory().permissions
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            true // The sync that follows says what is wrong.
        }
    }

    private suspend fun fetch(granted: Set<String>) {
        val existing = _days.value
        val known = settingsStore.syncMemory().permissions
        val sharesMore = granted.any { it !in known && it !in health.permissions.background }
        val window = SyncWindow.next(if (sharesMore) emptyMap() else existing, today = DayKey.of(now()))
        val outcome = SyncEngine.run(health.source(granted), existing, window, now()) { progress ->
            _sync.update { it.copy(progress = progress) }
        }
        val worked = outcome.loadedAnything || outcome.failures.isEmpty()
        lock.withLock {
            val lastSync = if (worked) now() else _sync.value.lastSync
            _sync.update { it.copy(log = outcome.log, lastSync = lastSync) }
            _problem.value = if (worked) null else AppProblem(outcome.failures.first().message ?: "Couldn’t sync right now.")
            show(outcome.days)
            store.saveDays(outcome.days, config = _settings.value.analysis.load)
            // A metric that failed has to be asked for over the whole window again.
            settingsStore.remember(SyncMemory(lastSync, if (outcome.failures.isEmpty()) granted else known))
        }
    }

    private companion object {
        val STALE_AFTER: Duration = Duration.ofMinutes(15)
    }
}
