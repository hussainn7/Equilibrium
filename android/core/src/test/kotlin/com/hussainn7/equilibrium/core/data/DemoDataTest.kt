package com.hussainn7.equilibrium.core.data

import com.hussainn7.equilibrium.core.Fixtures
import com.hussainn7.equilibrium.core.at
import com.hussainn7.equilibrium.core.engine.Analyzer
import com.hussainn7.equilibrium.core.engine.BriefEngine
import com.hussainn7.equilibrium.core.engine.Stats
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import kotlinx.serialization.encodeToString
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DemoDataTest {
    @Test
    fun demoIsPlausibleAndNeverInTheFuture() {
        for (hour in listOf(0.7, 3.0, 9.0, 15.0, 23.5)) {
            val now = at("2026-06-17", hour)
            val demo = DemoData.generate(now = now)
            assertEquals(120, demo.days.size)
            for (day in demo.days.values) {
                assertTrue(day.sleepSessions.all { it.end <= now })
                assertTrue(day.workouts.all { it.end <= now })
                assertTrue(day.hrSamples.all { it.t <= now })
            }
            val all = Analyzer.run(demo.days)
            val scores = all.values.mapNotNull { it.recovery?.score }
            assertTrue(scores.min() < 40)
            assertTrue(scores.max() > 75)
            assertTrue(scores.average() in 50.0..68.0)
            val recent = DayKey.last(28, "2026-06-16").mapNotNull { all[it]?.load?.score }
            assertTrue(Stats.mean(recent) in 25.0..60.0, "${Stats.mean(recent)}")
            assertTrue(recent.max() > 60)
            val today = all.getValue("2026-06-17")
            assertNotNull(today.recovery)
            assertTrue(BriefEngine.brief(today, isToday = true, hour = hour.toInt()).headline.isNotEmpty())
        }
    }

    /** The fixtures are Swift demo days with a few bent on purpose, so the rest must be identical here. */
    @Test
    fun demoIsTheSameAsOnIos() {
        val bent = setOf(
            "2026-05-24", "2026-05-28", "2026-06-02", "2026-06-03", "2026-06-05", "2026-06-08", "2026-06-10",
        ) + DayKey.last(7, "2026-05-14")
        val now = at("2026-06-17", 22.0, Fixtures.zone)
        val demo = DemoData.generate(count = 60, seed = 7uL, now = now, zone = Fixtures.zone).days
        // Through JSON, because files hold whole seconds.
        val stored: Map<String, DayRecord> = EquilibriumJson.decodeFromString(EquilibriumJson.encodeToString(demo))
        val compared = Fixtures.days.filterKeys { it !in bent }
        assertEquals(45, compared.size)
        for ((key, want) in compared) {
            val got = stored.getValue(key)
            assertEquals(want, if (want.hrSamples.isEmpty()) got.copy(hrSamples = emptyList()) else got, key)
        }
    }
}
