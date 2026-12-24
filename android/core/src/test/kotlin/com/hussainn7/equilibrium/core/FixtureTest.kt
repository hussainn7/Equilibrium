package com.hussainn7.equilibrium.core

import com.hussainn7.equilibrium.core.engine.Analyzer
import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.engine.Brief
import com.hussainn7.equilibrium.core.engine.BriefEngine
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.LoadTrend
import com.hussainn7.equilibrium.core.engine.RecoveryFactor
import com.hussainn7.equilibrium.core.engine.Vital
import com.hussainn7.equilibrium.core.engine.VitalState
import com.hussainn7.equilibrium.core.model.rounded
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Test
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The same days must give the same scores on iOS and Android. Both test suites read `shared/fixtures`. */
class FixtureTest {
    @Serializable
    private data class Expected(
        val load: Double,
        val loadIsEstimate: Boolean,
        val zoneMinutes: List<Double>,
        val sleepScore: Double,
        val needMinutes: Double,
        val debtMinutes: Double,
        val nextNeedMinutes: Double,
        val consistency: Double? = null,
        val recovery: Int? = null,
        val pulls: Map<RecoveryFactor, Double>,
        val targetLow: Double,
        val targetHigh: Double,
        val state: BalanceState,
        val weekRatio: Double? = null,
        val trend: LoadTrend? = null,
        val vitals: Map<Vital, VitalState>,
        val flagged: List<Vital>,
        val workoutLoads: List<Double?>,
        val brief: Brief,
        val eveningBrief: Brief,
        val pastBrief: Brief,
    )

    // Adding zero turns -0.0 into 0.0, which data classes would otherwise tell apart.
    private fun round4(v: Double): Double = (v * 10_000).rounded() / 10_000 + 0.0

    private fun expected(day: DaySummary): Expected {
        val sleep = day.sleep!!
        return Expected(
            load = round4(day.load.score),
            loadIsEstimate = day.load.isEstimate,
            zoneMinutes = day.load.zoneMinutes.map(::round4),
            sleepScore = round4(sleep.score),
            needMinutes = round4(sleep.needMinutes),
            debtMinutes = round4(sleep.debtMinutes),
            nextNeedMinutes = round4(sleep.nextNeedMinutes),
            consistency = sleep.consistency?.let(::round4),
            recovery = day.recovery?.score,
            pulls = day.recovery?.components.orEmpty().associate { it.factor to round4(it.pull) },
            targetLow = round4(day.balance.targetLow),
            targetHigh = round4(day.balance.targetHigh),
            state = day.balance.state,
            weekRatio = day.balance.weekRatio?.let(::round4),
            trend = day.balance.trend,
            vitals = day.vitals.associate { it.vital to it.state },
            flagged = day.flagged,
            workoutLoads = day.record.workouts.map { workout -> workout.load?.let(::round4) },
            brief = BriefEngine.brief(day, isToday = true, hour = 9),
            eveningBrief = BriefEngine.brief(day, isToday = true, hour = 21),
            pastBrief = BriefEngine.brief(day, isToday = false, hour = 9),
        )
    }

    @Test
    fun scoresMatchTheSharedFixtures() {
        // Strict on purpose: a field added on iOS has to be compared here too.
        val want = Json.decodeFromString<Map<String, Expected>>(Fixtures.expectedText)
        val got = Analyzer.run(Fixtures.days, zone = ZoneOffset.UTC).mapValues { expected(it.value) }
        assertEquals(want.keys, got.keys)
        for ((key, value) in want) assertEquals(value, got[key], key)
        assertEquals(BalanceState.entries.toSet(), want.values.map { it.state }.toSet())
        assertTrue(want.values.any { it.flagged.isNotEmpty() })
    }
}
