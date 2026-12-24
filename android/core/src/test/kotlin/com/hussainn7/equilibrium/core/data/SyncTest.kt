package com.hussainn7.equilibrium.core.data

import com.hussainn7.equilibrium.core.at
import com.hussainn7.equilibrium.core.data.SyncLogEntry.Outcome
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.Workout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SyncTest {
    private class Source(private vararg val list: SyncStep) : HealthSource {
        override fun steps(window: SyncWindow) = list.toList()
    }

    private val window = SyncWindow(from = "2026-06-01", to = "2026-06-03")

    @Test
    fun oneBrokenMetricDoesNotStopTheRest() = runTest {
        val source = Source(
            SyncStep.daily(SyncMetric.SPO2, window, { _, _ -> throw NotSharedException() }) { v: Double -> copy(spo2 = v) },
            SyncStep.daily(SyncMetric.STEPS, window, { _, _ -> throw IOException("Bad") }) { v: Int -> copy(steps = v) },
            SyncStep.daily(SyncMetric.HRV, window, { _, _ -> mapOf("2026-06-02" to 61.0, "2020-01-01" to 5.0) }) { copy(hrv = it) },
            SyncStep.lists(SyncMetric.SLEEP, window, { _, _ -> emptyMap() }) { copy(sleepSessions = it) },
        )
        val now = at("2026-06-03", 12.0)
        val old = DayRecord("2026-06-02", steps = 900)
        val outcome = SyncEngine.run(source, mapOf("2026-06-02" to old), window, now)
        assertEquals(DayRecord("2026-06-02", hrv = 61.0, steps = 900, syncedAt = now), outcome.days["2026-06-02"])
        assertNull(outcome.days["2020-01-01"])
        assertEquals(
            listOf(
                SyncLogEntry(SyncMetric.SLEEP, Outcome.EMPTY),
                SyncLogEntry(SyncMetric.HRV, Outcome.LOADED, days = 1),
                SyncLogEntry(SyncMetric.SPO2, Outcome.NOT_SHARED),
                SyncLogEntry(SyncMetric.STEPS, Outcome.FAILED, message = "Bad"),
            ),
            outcome.log,
        )
        assertEquals(listOf(SyncMetric.STEPS), outcome.failures.map { it.metric })
        assertTrue(outcome.loadedAnything)
    }

    @Test
    fun halfReadDayBeforeTheWindowIsIgnored() = runTest {
        val window = SyncWindow(from = "2026-06-02", to = "2026-06-03")
        val source = Source(
            SyncStep.daily(SyncMetric.STEPS, window, { _, _ -> mapOf("2026-06-01" to 40, "2026-06-02" to 8000) }) { copy(steps = it) },
        )
        val old = DayRecord("2026-06-01", steps = 9000)
        val outcome = SyncEngine.run(source, mapOf("2026-06-01" to old), window, at("2026-06-03", 12.0))
        assertEquals(9000, outcome.days["2026-06-01"]?.steps)
        assertEquals(8000, outcome.days["2026-06-02"]?.steps)
    }

    @Test
    fun atMostThreeStepsRunAtOnceAndProgressCountsUp() = runTest {
        var running = 0
        var most = 0
        val steps = SyncMetric.entries.map { metric ->
            SyncStep(metric) {
                running += 1
                most = maxOf(most, running)
                delay(100)
                running -= 1
                SyncStep.Patch(0) {}
            }
        }
        val progress = mutableListOf<SyncProgress>()
        SyncEngine.run(Source(*steps.toTypedArray()), emptyMap(), window) { progress += it }
        assertEquals(3, most)
        assertEquals((0..steps.size).toList(), progress.map { it.done })
        assertEquals(1.0, progress.last().fraction)
    }

    @Test
    fun cancellingStopsTheSync() = runTest {
        val started = CompletableDeferred<Unit>()
        var cancelled = false
        val source = Source(
            SyncStep(SyncMetric.HRV) {
                started.complete(Unit)
                try {
                    awaitCancellation()
                } catch (e: CancellationException) {
                    cancelled = true
                    throw e
                }
            },
        )
        val job = launch { SyncEngine.run(source, emptyMap(), window) }
        started.await()
        job.cancelAndJoin()
        assertTrue(cancelled)
    }

    @Test
    fun aDeletedWorkoutGoesAwayAndAnEmptyFirstReplyDeletesNothing() = runTest {
        suspend fun sync(day: DayRecord): Map<String, DayRecord> {
            val days = mapOf(day.date to day)
            val window = SyncWindow.next(days, today = "2026-06-30")
            val source = Source(SyncStep.lists(SyncMetric.WORKOUTS, window, { _, _ -> emptyMap() }) { copy(workouts = it) })
            return SyncEngine.run(source, days, window).days
        }
        val start = at("2026-06-29", 18.0)
        val run = Workout("a", "Run", start, start.plusSeconds(1800))
        val day = DayRecord("2026-06-29", steps = 4000, workouts = listOf(run), syncedAt = start)
        val after = sync(day)
        assertEquals(emptyList(), after.getValue("2026-06-29").workouts)
        assertEquals(4000, after.getValue("2026-06-29").steps)
        assertEquals(1, after.size, "no empty days are made up")

        // From an imported file, or from the source used before.
        assertEquals(listOf(run), sync(day.copy(syncedAt = null)).getValue("2026-06-29").workouts)
    }

    /** Days with every kind of data, synced on this phone. */
    private fun synced(keys: List<String>) = DemoData.generate(now = at("2026-06-30", 15.0)).days.filterKeys { it in keys }

    @Test
    fun windowShrinksAfterTheFirstSync() {
        val first = SyncWindow.next(emptyMap(), today = "2026-06-30")
        assertEquals("2026-04-02", first.from(SyncMetric.SLEEP))
        assertEquals("2026-06-03", first.from(SyncMetric.HEART_RATE))
        assertTrue(first.isNew(SyncMetric.SLEEP))

        val next = SyncWindow.next(synced(DayKey.last(60, "2026-06-29")), today = "2026-06-30")
        assertEquals("2026-06-25", next.from(SyncMetric.SLEEP))
        assertEquals("2026-06-25", next.from(SyncMetric.HEART_RATE), "an evening may arrive days later")
        assertFalse(next.isNew(SyncMetric.SLEEP))
    }

    @Test
    fun everyMetricCatchesUpOnItsOwn() {
        // The band was in a drawer for ten days while the phone counted steps,
        // and blood oxygen failed on the very first sync.
        val drawer = DayKey.last(10, "2026-06-30")
        val days = synced(DayKey.last(60, "2026-06-30")).mapValues { (key, day) ->
            if (key in drawer) DayRecord(key, steps = day.steps, syncedAt = day.syncedAt) else day.copy(spo2 = null)
        }
        val next = SyncWindow.next(days, today = "2026-06-30")
        assertEquals("2026-06-26", next.from(SyncMetric.STEPS))
        assertEquals("2026-06-16", next.from(SyncMetric.SLEEP))
        assertEquals("2026-06-16", next.from(SyncMetric.HEART_RATE))
        assertEquals("2026-04-02", next.from(SyncMetric.SPO2))

        // The clock was ahead for a while.
        val ahead = SyncWindow.next(synced(listOf("2026-06-30")), today = "2026-06-20")
        assertEquals("2026-06-16", ahead.from(SyncMetric.SLEEP))
    }
}
