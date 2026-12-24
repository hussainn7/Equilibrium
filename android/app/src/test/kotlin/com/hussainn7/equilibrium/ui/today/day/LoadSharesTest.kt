package com.hussainn7.equilibrium.ui.today.day

import com.hussainn7.equilibrium.core.engine.LoadConfig
import com.hussainn7.equilibrium.core.engine.LoadEngine
import com.hussainn7.equilibrium.core.engine.LoadResult
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.Workout
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.days
import com.hussainn7.equilibrium.ui.shell.PhoneSettings
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LoadSharesTest {
    @get:Rule
    val phone = PhoneSettings()

    private val tau = LoadConfig().tau
    private val summary = days(10).getValue(TODAY)

    private fun workout(name: String, hour: Int, raw: Double): Workout {
        val start = DayKey.startOfDay(TODAY)!!.plusSeconds(hour * 3600L)
        return Workout(name, name, start, start.plusSeconds(55 * 60), load = LoadEngine.score(raw, tau))
    }

    private fun day(raw: Double, vararg workouts: Workout) = summary.copy(
        record = summary.record.copy(workouts = workouts.toList()),
        load = LoadResult(LoadEngine.score(raw, tau), raw, listOf(200.0, 50.0, 0.0, 0.0, 0.0), averageHR = null, peakHR = null, isEstimate = false),
    )

    @Test
    fun `whole points always add up to the load`() {
        for (total in listOf(1, 13, 57, 100)) {
            assertEquals(total, LoadShare.split(total, listOf(1.0, 1.0, 1.0)).sum())
            assertEquals(total, LoadShare.split(total, listOf(0.2, 7.7, 0.0, 3.3)).sum())
        }
        assertEquals(listOf(4, 3, 3), LoadShare.split(10, listOf(1.0, 1.0, 1.0)))
        assertEquals(listOf(0, 0), LoadShare.split(10, listOf(0.0, 0.0)))
    }

    @Test
    fun `workouts come in order, then the rest of the day`() {
        val shares = LoadShare.all(day(raw = 40.0, workout("Run", 18, 20.0), workout("Swim", 7, 10.0)), tau)
        assertEquals(listOf("Swim", "Run", "The rest of the day"), shares.map { it.name })
        assertEquals(listOf("07:00, 55 min", "18:00, 55 min", null), shares.map { it.detail })
        assertEquals(shares[0].points * 2.0, shares[1].points.toDouble(), 1.0, "Twice the effort, twice the share")
        assertEquals(shares[0].points, shares[2].points)
    }

    @Test
    fun `the same run from two apps takes no more than the day`() {
        val shares = LoadShare.all(day(raw = 20.0, workout("Run", 18, 20.0), workout("Running", 18, 20.0)), tau)
        assertEquals(0, shares.last().points)
        assertEquals(LoadEngine.score(20.0, tau), shares.sumOf { it.points }.toDouble(), 0.5)
    }

    @Test
    fun `a day without workouts is one share, a day without load none`() {
        assertEquals(listOf("Your day"), LoadShare.all(day(raw = 12.0), tau).map { it.name })
        assertTrue(LoadShare.all(day(raw = 0.0), tau).isEmpty())
    }

    @Test
    fun `zones are compared with earlier days that had heart rate`() {
        val easy = day(raw = 10.0)
        val estimated = easy.copy(load = easy.load.copy(isEstimate = true))
        val zones = ZoneTime.all(easy, List(7) { easy })
        assertEquals(listOf(0, 1, 2), zones.map { it.zone }, "Hard zones without time stay away")
        assertEquals(200.0..200.0, zones.first().usual)
        assertNull(ZoneTime.all(easy, List(6) { easy } + List(5) { estimated }).first().usual)
        assertTrue(ZoneTime.all(estimated, List(7) { easy }).isEmpty())
    }
}
