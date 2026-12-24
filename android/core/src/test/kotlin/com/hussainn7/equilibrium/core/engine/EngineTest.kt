package com.hussainn7.equilibrium.core.engine

import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.HRSample
import com.hussainn7.equilibrium.core.model.HRVKind
import com.hussainn7.equilibrium.core.model.JournalEntry
import com.hussainn7.equilibrium.core.model.JournalFactor
import com.hussainn7.equilibrium.core.model.SleepSession
import com.hussainn7.equilibrium.core.model.Night
import com.hussainn7.equilibrium.core.model.SleepStage
import com.hussainn7.equilibrium.core.model.StageSpan
import org.junit.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EngineTest {
    private val start = Instant.ofEpochSecond(1_780_000_000)

    private fun day(key: String, hrv: Double? = null, rhr: Double? = null) =
        DayRecord(date = key, hrv = hrv, restingHR = rhr)

    private fun slept(key: String, minutes: Double): DayRecord {
        val wake = DayKey.startOfDay(key)!!.plusSeconds(7 * 3600)
        val bed = wake.minusSeconds(((minutes + 20) * 60).toLong())
        return day(key).copy(sleepSessions = listOf(SleepSession(key, bed, wake, minutes, minutesAwake = 20.0)))
    }

    private fun history(count: Int, until: String, make: (String, Int) -> DayRecord): Map<String, DayRecord> =
        DayKey.last(count, until).mapIndexed { index, key -> key to make(key, index) }.toMap()

    // Load

    @Test
    fun loadRisesWithIntensityAndStaysOnScale() {
        fun score(bpm: Double, minutes: Int) = LoadEngine.day(
            day("2026-06-01", rhr = 55.0).copy(hrSamples = List(minutes) { HRSample(start.plusSeconds(it * 60L), bpm) }),
        ).score
        assertTrue(score(165.0, 60) > score(110.0, 60))
        assertEquals(0.0, score(60.0, 600))
        assertTrue(score(190.0, 1400) <= 100)
        assertEquals(63.2, LoadEngine.score(raw = 450.0), absoluteTolerance = 0.1)
    }

    @Test
    fun gapsDoNotInflateLoad() {
        val record = day("2026-06-01", rhr = 55.0)
            .copy(hrSamples = listOf(HRSample(start, 150.0), HRSample(start.plusSeconds(6 * 3600), 150.0)))
        assertEquals(6.0, LoadEngine.day(record).zoneMinutes.sum())
    }

    // Sleep

    @Test
    fun debtSettlesInsteadOfClimbingToTheCap() {
        val days = history(90, "2026-06-30") { key, _ -> slept(key, 435.0) }
        val last = SleepEngine.analyze(days).getValue("2026-06-30")
        assertEquals(140.0, last.debtMinutes, absoluteTolerance = 5.0)
        assertTrue(last.needMinutes < 500)
    }

    @Test
    fun sleepingEnoughClearsDebt() {
        val days = history(20, "2026-06-20") { key, i -> slept(key, if (i < 5) 300.0 else 500.0) }
        assertEquals(0.0, SleepEngine.analyze(days).getValue("2026-06-20").debtMinutes)
        val withoutLastNight = days + ("2026-06-20" to day("2026-06-20"))
        assertFalse(SleepEngine.analyze(withoutLastNight).getValue("2026-06-20").hasData)
    }

    @Test
    fun regularSleeperIsConsistent() {
        val days = history(10, "2026-06-20") { key, _ -> slept(key, 450.0) }
        val consistency = assertNotNull(SleepEngine.analyze(days).getValue("2026-06-20").consistency)
        assertEquals(100.0, consistency, absoluteTolerance = 0.01)
    }

    // Recovery

    @Test
    fun recoveryFollowsHrvAndRestingHeartRate() {
        val past = List(30) { day("d$it", hrv = 60.0 + it % 5, rhr = 55.0 + it % 3) }
        fun score(hrv: Double, rhr: Double) = RecoveryEngine.compute(day("t", hrv, rhr), past, 90.0)!!.score
        assertTrue(score(75.0, 51.0) > 75)
        assertTrue(score(42.0, 64.0) < 35)
        assertTrue(score(62.0, 56.0) in 50..70)
    }

    @Test
    fun recoveryNeedsAHeartMetricAndReportsCalibration() {
        assertNull(RecoveryEngine.compute(day("t"), emptyList(), 90.0))
        val result = RecoveryEngine.compute(day("t", hrv = 60.0), listOf(day("a", hrv = 58.0)), null)!!
        assertTrue(result.isCalibrating)
        assertEquals(1.0, result.components.sumOf { it.weight }, absoluteTolerance = 1e-9)
    }

    @Test
    fun hrvKindsNeverShareABaseline() {
        val past = List(30) { day("d$it", hrv = 120.0, rhr = 55.0).copy(hrvKind = HRVKind.SDNN) }
        val today = day("t", hrv = 60.0, rhr = 55.0).copy(hrvKind = HRVKind.RMSSD)
        val hrv = RecoveryEngine.compute(today, past, 90.0)!!.components.first { it.factor == RecoveryFactor.HRV }
        assertNull(hrv.normal)
        assertEquals(0.5, hrv.score)
    }

    // Balance

    @Test
    fun targetFollowsRecovery() {
        val usual = List(28) { 40.0 }
        val low = BalanceEngine.compute(recovery = 20, load = 40.0, previousLoads = usual)
        val high = BalanceEngine.compute(recovery = 90, load = 40.0, previousLoads = usual)
        assertTrue(low.targetHigh < high.targetLow)
        assertEquals(BalanceState.OVER, low.state)
        assertEquals(BalanceState.ROOM, high.state)
        assertEquals(BalanceState.BALANCED, BalanceEngine.compute(60, 40.0, usual).state)
        assertEquals(BalanceState.UNKNOWN, BalanceEngine.compute(null, 40.0, usual).state)
        assertEquals(LoadTrend.STEADY, low.trend)
    }

    // Vitals and journal

    @Test
    fun vitalsFlagOnlyWhatMatters() {
        val past = List(20) { day("d$it", hrv = 60.0 + it % 4, rhr = 55.0).copy(respiratoryRate = 14.0) }
        val bad = VitalsEngine.evaluate(day("t", hrv = 30.0, rhr = 66.0).copy(respiratoryRate = 14.0), past)
        assertEquals(listOf(Vital.HRV, Vital.RESTING_HR), VitalsEngine.flagged(bad, emptyList()))
        val great = VitalsEngine.evaluate(day("t", hrv = 95.0, rhr = 55.0), past)
        assertEquals(emptyList(), VitalsEngine.flagged(great, great))
    }

    @Test
    fun journalUsesLoggedDaysOnly() {
        val entries = List(10) { i ->
            JournalEntry("d$i", if (i < 4) setOf(JournalFactor.ALCOHOL) else emptySet())
        }.associateBy { it.date }
        val recovery = List(10) { "d$it" to if (it < 4) 40 else 70 }.toMap() + ("unlogged" to 1)
        val effect = JournalEngine.effects(entries, recovery).single()
        assertEquals(JournalFactor.ALCOHOL, effect.factor)
        assertEquals(-30.0, effect.delta)
    }

    // Brief

    @Test
    fun briefWithoutDataAsksToWait() {
        val day = Analyzer.run(mapOf("2026-06-17" to day("2026-06-17"))).getValue("2026-06-17")
        assertEquals("Waiting for last night", BriefEngine.brief(day, isToday = true, hour = 8).headline)
    }

    @Test
    fun nightIsStoredInTwoMinuteSteps() {
        val start = Instant.ofEpochSecond(1_781_000_000)
        fun span(stage: SleepStage, from: Long, to: Long) =
            StageSpan(stage, start.plusSeconds(from * 60), start.plusSeconds(to * 60))
        val night = Night.of(
            SleepSession(
                id = "n", start = start, end = start.plusSeconds(20 * 60), minutesAsleep = 14.0, minutesAwake = 2.0,
                stages = listOf(
                    span(SleepStage.LIGHT, 2, 8), span(SleepStage.AWAKE, 0, 2),
                    span(SleepStage.DEEP, 8, 14), span(SleepStage.REM, 16, 20),
                ),
            ),
        )
        assertEquals("allldddurr", night.track)
        assertEquals(
            listOf(SleepStage.LIGHT, SleepStage.LIGHT, SleepStage.DEEP, SleepStage.UNKNOWN, SleepStage.REM),
            night.parts(5),
        )
    }
}
