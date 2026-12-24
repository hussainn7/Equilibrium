package com.hussainn7.equilibrium.data

import com.hussainn7.equilibrium.core.data.HealthSource
import com.hussainn7.equilibrium.core.data.Snapshot
import com.hussainn7.equilibrium.core.data.SyncMetric
import com.hussainn7.equilibrium.core.data.SyncStep
import com.hussainn7.equilibrium.core.data.SyncWindow
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.JournalEntry
import com.hussainn7.equilibrium.core.model.JournalFactor
import com.hussainn7.equilibrium.data.health.HealthAccess
import com.hussainn7.equilibrium.data.health.HealthPermissions
import com.hussainn7.equilibrium.data.health.HealthStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val today = "2026-06-17"
    private var now: Instant = LocalDate.parse(today).atTime(15, 0).atZone(ZoneId.systemDefault()).toInstant()
    private val background = mutableListOf<Boolean>()
    private var snapshots = 0
    private var wipes = 0

    private class Health : HealthAccess {
        override var status = HealthStatus.AVAILABLE
        override val permissions = HealthPermissions(setOf("sleep", "steps"), setOf("history"), setOf("background"))
        var granted = setOf("sleep")
        val windows = mutableListOf<SyncWindow>()
        var broken = false
        var fetch: suspend () -> Map<String, Int> = { mapOf("2026-06-16" to 8000, "2026-06-17" to 4000) }

        override suspend fun granted() = granted
        override fun source(granted: Set<String>) = object : HealthSource {
            override fun steps(window: SyncWindow): List<SyncStep> {
                windows += window
                return listOfNotNull(
                    SyncStep.daily(SyncMetric.STEPS, window, { _, _ -> fetch() }) { copy(steps = it) },
                    SyncStep(SyncMetric.HRV) { throw IOException("Broken") }.takeIf { broken },
                )
            }
        }
    }

    private val health = Health()

    // A second store on the same file is only allowed once the first one is gone, so tests share it.
    private val settingsStore by lazy { SettingsStore(File(folder.root, "settings.preferences_pb")) }

    private fun repository() = AppRepository(
        directory = folder.root,
        settingsStore = settingsStore,
        health = health,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        scheduleBackgroundSync = { background += it },
        onSnapshot = { snapshots++ },
        onWipe = { wipes++ },
        now = { now },
    )

    private fun entry(day: String) = JournalEntry(day, setOf(JournalFactor.SAUNA))

    @Test
    fun demoFillsEverythingAndSurvivesARestart() = runBlocking<Unit> {
        val repository = repository()
        repository.startDemo().join()
        assertTrue(repository.settings.value.isDemo)
        assertEquals(120, repository.summaries.value.size)
        assertNotNull(repository.brief(today)?.action)
        assertNull(repository.brief("2026-06-01")?.action)
        assertNull(repository.brief("2020-01-01"))
        val snapshot = assertNotNull(Snapshot.read(folder.root))
        assertTrue(snapshot.isDemo)
        assertEquals(today, snapshot.date)

        val restarted = repository()
        restarted.isLoading.first { !it }
        assertEquals(repository.summaries.value, restarted.summaries.value)
    }

    @Test
    fun widgetsHearOfWordsInsteadOfScores() = runBlocking<Unit> {
        val repository = repository()
        repository.startDemo().join()
        val before = snapshots
        repository.updateSettings { it.copy(hideScores = true) }.join()
        assertEquals(before + 1, snapshots)
        assertTrue(assertNotNull(Snapshot.read(folder.root)).hidesScores)
        repository.updateSettings { it.copy(theme = Theme.DARK) }.join()
        assertEquals(before + 1, snapshots)
    }

    @Test
    fun demoNeverTouchesRealData() = runBlocking<Unit> {
        val repository = repository()
        repository.connect().join()
        repository.saveJournal(entry("2026-06-16")).join()
        repository.saveJournal(entry("2026-06-10")).join()
        repository.clearJournal("2026-06-10").join()
        repository.startDemo().join()
        repository.saveJournal(entry(today)).join()
        assertEquals(120, repository.days.value.size)

        repository.disconnect().join()
        assertEquals(setOf("2026-06-16", "2026-06-17"), repository.days.value.keys)
        assertEquals(mapOf("2026-06-16" to entry("2026-06-16")), repository.journal.value)
    }

    @Test
    fun aNewPermissionBringsBackTheWholeHistory() = runBlocking<Unit> {
        val repository = repository()
        repository.connect().join()
        repository.sync().join()
        health.granted += "background"
        repository.sync().join()
        health.granted += "history"
        repository.sync().join()
        repository.connect().join()
        val whole = DayKey.addDays(today, -89)
        val recent = DayKey.addDays(today, -4)
        assertEquals(listOf(whole, recent, recent, whole, whole), health.windows.map { it.from(SyncMetric.STEPS) })
        assertEquals(listOf(false, false, true, true, true), background)
        assertEquals(now, repository.sync.value.lastSync)
        assertNull(repository.problem.value)
    }

    @Test
    fun comingBackSyncsWhenItIsTimeOrAccessChanged() = runBlocking<Unit> {
        val repository = repository()
        repository.refresh().join()
        assertEquals(0, health.windows.size)
        repository.connect().join()
        repository.refresh().join()
        assertEquals(1, health.windows.size)
        health.granted += "steps"
        repository.refresh().join()
        repository.refresh().join()
        assertEquals(2, health.windows.size)
        now = now.plusSeconds(3600)
        repository.refresh().join()
        assertEquals(3, health.windows.size)
        // The clock was an hour ahead.
        now = now.minusSeconds(3600)
        repository.refresh().join()
        assertEquals(4, health.windows.size)
    }

    @Test
    fun aMetricThatAlwaysFailsDoesNotBringBackTheWholeHistory() = runBlocking<Unit> {
        val repository = repository()
        health.broken = true
        health.granted += "history"
        repository.connect().join()
        repository.sync().join()
        assertEquals(listOf(DayKey.addDays(today, -89), DayKey.addDays(today, -4)), health.windows.map { it.from(SyncMetric.STEPS) })
        assertEquals(DayKey.addDays(today, -89), health.windows.last().from(SyncMetric.HRV))
    }

    @Test
    fun aFailedSyncKeepsTheDaysAndSaysWhy() = runBlocking<Unit> {
        val repository = repository()
        repository.connect().join()
        val days = repository.days.value
        health.fetch = { throw IOException("Too many requests") }
        now = now.plusSeconds(3600)
        repository.refresh().join()
        assertEquals("Too many requests", repository.problem.value?.message)
        assertEquals(days, repository.days.value)
        assertEquals(now.minusSeconds(3600), repository.sync.value.lastSync)
        assertFalse(repository.sync.value.isSyncing)
    }

    @Test
    fun problemsWithHealthConnectComeWithAFix() = runBlocking<Unit> {
        val repository = repository()
        health.status = HealthStatus.NEEDS_UPDATE
        repository.connect().join()
        assertEquals(AppProblem.Fix.INSTALL_HEALTH_CONNECT, repository.problem.value?.fix)
        health.status = HealthStatus.AVAILABLE
        health.granted = setOf("history")
        repository.sync().join()
        assertEquals("Nothing is shared with Equilibrium yet.", repository.problem.value?.message)
        health.granted = setOf("sleep")
        health.fetch = { emptyMap() }
        repository.connect().join()
        assertEquals(AppProblem.Fix.OPEN_HEALTH_CONNECT, repository.problem.value?.fix)
    }

    @Test
    fun wipeStopsARunningSyncAndRemovesEverything() = runBlocking<Unit> {
        val repository = repository()
        repository.connect().join()
        repository.updateSettings { it.copy(age = 44, onboarded = true) }.join()
        health.fetch = { awaitCancellation() }
        val sync = repository.sync()
        repository.sync.first { it.progress != null }
        repository.wipe().join()
        assertTrue(sync.isCancelled)
        assertEquals(Settings(), repository.settings.value)
        assertEquals(SyncState(), repository.sync.value)
        assertTrue(repository.summaries.value.isEmpty())
        assertFalse(File(folder.root, Snapshot.FILE_NAME).exists())
        assertFalse(File(folder.root, "health/days.json").exists())
        assertFalse(background.last())
        assertEquals(1, wipes)
    }

    @Test
    fun exportAndImportBringEverythingBack() = runBlocking<Unit> {
        val repository = repository()
        repository.connect().join()
        repository.saveJournal(entry("2026-06-16")).join()
        val days = repository.days.value
        val file = repository.exportJson()
        repository.wipe().join()
        assertNull(repository.importJson("{}").await())
        assertEquals("This file isn’t an Equilibrium export.", repository.problem.value?.message)
        val added = assertNotNull(repository.importJson(file).await())
        assertNull(repository.problem.value)
        assertEquals(days, added.days)
        assertEquals(1, added.journal.size)
        assertEquals(days, repository.days.value)
        assertEquals(setOf("2026-06-16"), repository.journal.value.keys)
    }

    @Test
    fun quickChangesToADayBuildOnEachOther() = runBlocking<Unit> {
        val repository = repository()
        repository.connect().join()
        listOf(
            repository.editJournal(today) { (it ?: JournalEntry(today)).toggled(JournalFactor.STRESS) },
            repository.editJournal(today) { (it ?: JournalEntry(today)).copy(note = "late flight") },
            repository.editJournal(today) { (it ?: JournalEntry(today)).toggled(JournalFactor.SAUNA) },
        ).joinAll()
        val entry = assertNotNull(repository.journal.value[today])
        assertEquals(setOf(JournalFactor.STRESS, JournalFactor.SAUNA), entry.factors)
        assertEquals("late flight", entry.note)
        repository.editJournal(today) { null }.join()
        assertNull(repository.journal.value[today])
    }

    @Test
    fun settingsAreKeptAndChangeTheScores() = runBlocking<Unit> {
        val repository = repository()
        repository.startDemo().join()
        val before = repository.summaries.value.getValue(today).load.score
        repository.updateSettings {
            it.copy(maxHeartRate = 160, theme = Theme.DARK, hideScores = true, source = DataSource.NONE)
        }.join()
        assertTrue(repository.summaries.value.getValue(today).load.score > before)
        assertTrue(repository.settings.value.isDemo)
        val restarted = repository()
        restarted.isLoading.first { !it }
        assertEquals(repository.settings.value, restarted.settings.value)
    }

    @Test
    fun aNewDayMovesTheDemoAlong() = runBlocking<Unit> {
        val repository = repository()
        repository.startDemo().join()
        now = now.plusSeconds(24 * 3600)
        repository.refresh().join()
        assertEquals("2026-06-18", repository.today.value)
        assertNotNull(repository.brief("2026-06-18")?.action)
    }
}
