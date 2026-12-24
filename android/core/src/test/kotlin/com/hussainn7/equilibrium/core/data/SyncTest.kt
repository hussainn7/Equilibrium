package com.hussainn7.equilibrium.core.data

import com.hussainn7.equilibrium.core.at
import com.hussainn7.equilibrium.core.data.SyncLogEntry.Outcome
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SyncTest {
    private class Source(private vararg val list: SyncStep) : HealthSource {
        override fun steps(window: SyncWindow) = list.toList()
    }

    private val window = SyncWindow(from = "2026-06-01", to = "2026-06-03", heartRateFrom = "2026-06-02")

    @Test
    fun oneBrokenMetricDoesNotStopTheRest() = runTest {
        val source = Source(
            SyncStep.daily(SyncMetric.SPO2, { throw NotSharedException() }) { v: Double -> copy(spo2 = v) },
            SyncStep.daily(SyncMetric.STEPS, { throw IOException("Bad") }) { v: Int -> copy(steps = v) },
            SyncStep.daily(SyncMetric.HRV, { mapOf("2026-06-02" to 61.0, "2020-01-01" to 5.0) }) { copy(hrv = it) },
            SyncStep.daily(SyncMetric.SLEEP, { emptyMap<String, Double>() }) { this },
        )
        val now = at("2026-06-03", 12.0)
        val old = DayRecord("2026-06-02", steps = 900)
        val outcome = SyncEngine.run(source, mapOf("2026-06-02" to old), window, now)
        assertEquals(DayRecord("2026-06-02", hrv = 61.0, steps = 900, syncedAt = now), outcome.days["2026-06-02"])
        assertNull(outcome.days["2020-01-01"])
        assertEquals(
            listOf(
                SyncLogEntry(SyncMetric.SLEEP, Outcome.EMPTY),
                SyncLogEntry(SyncMetric.HRV, Outcome.LOADED, days = 2),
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
        val window = SyncWindow(from = "2026-06-02", to = "2026-06-03", heartRateFrom = "2026-05-30")
        val source = Source(
            SyncStep.daily(SyncMetric.STEPS, { mapOf("2026-06-01" to 40, "2026-06-02" to 8000) }) { copy(steps = it) },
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
    fun windowShrinksAfterTheFirstSync() {
        val first = SyncWindow.next(emptyMap(), today = "2026-06-30")
        assertEquals("2026-04-02", first.from)
        assertEquals("2026-06-03", first.heartRateFrom)

        val synced = at("2026-06-29", 12.0)
        val days = DayKey.last(60, "2026-06-29")
            .associateWith { DayRecord(it, syncedAt = synced, hrSyncedAt = synced) }
        val next = SyncWindow.next(days, today = "2026-06-30")
        assertEquals("2026-06-25", next.from)
        assertEquals("2026-06-29", next.heartRateFrom, "yesterday was fetched before it ended")
    }
}
