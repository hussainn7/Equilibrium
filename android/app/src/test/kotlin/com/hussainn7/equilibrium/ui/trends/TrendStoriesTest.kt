package com.hussainn7.equilibrium.ui.trends

import com.hussainn7.equilibrium.core.engine.FactorEffect
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.JournalFactor
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.charts.ClockHours
import com.hussainn7.equilibrium.ui.shell.PhoneSettings
import org.junit.Rule
import org.junit.Test
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** [count] days ending today, which is 0 days ago. */
internal fun history(count: Int, day: (ago: Int, TrendDay) -> TrendDay): TrendHistory =
    TrendHistory(TODAY, DayKey.last(count, TODAY).mapIndexed { i, key -> day(count - 1 - i, TrendDay(key)) })

private fun String?.plain() = this?.replace(' ', ' ')

class TrendStoriesTest {
    @get:Rule val phone = PhoneSettings()

    private val nothing = history(1) { _, day -> day }

    private fun story(metric: TrendMetric, history: TrendHistory, period: TrendPeriod = TrendPeriod.WEEK, showsScores: Boolean = true) =
        TrendStories.story(metric, period, history, showsScores)

    @Test
    fun `nothing at all`() {
        for (period in TrendPeriod.entries) {
            assertEquals("No ranges yet", story(TrendMetric.BALANCE, nothing, period).headline)
            assertEquals("Nothing to show yet", story(TrendMetric.RECOVERY, nothing, period).headline)
            assertEquals("Load shows up here after the first days with your band.", story(TrendMetric.LOAD, nothing, period).detail)
            assertEquals("No nights yet", story(TrendMetric.SLEEP, nothing, period).headline)
            assertEquals("Nothing to show yet", story(TrendMetric.HEART_RATE, nothing, period).headline)
        }
    }

    // Balance

    private fun ranges(vararg loads: Double?) =
        history(loads.size) { ago, day -> day.copy(load = loads[loads.size - 1 - ago], range = 40.0..60.0) }

    @Test
    fun `days against their range`() {
        fun words(vararg loads: Double?) = story(TrendMetric.BALANCE, ranges(*loads)).let { it.headline to it.detail }
        assertEquals("Over range on 1 of 3 days" to "Inside it on 1, below it on 1.", words(70.0, 50.0, 20.0, 10.0))
        assertEquals("Over range on 1 of 1 day" to null, words(null, 90.0))
        assertEquals("In range on 2 of 3 days" to "Below it on the other.", words(50.0, 50.0, 20.0, 10.0))
        assertEquals("In range on 2 of 2 days" to null, words(50.0, 50.0, 10.0))
        assertEquals("Never over your range" to "Below it on 2 days, inside it on 1.", words(20.0, 20.0, 50.0, 10.0))
        assertEquals("Never over your range" to "Below it on the one day so far.", words(20.0, 10.0))
        assertEquals("Never over your range" to "Below it on all 2 days so far.", words(20.0, 20.0, 10.0))
    }

    @Test
    fun `loads are compared as they are shown`() {
        val history = history(3) { _, day -> day.copy(load = 60.4, range = 39.6..60.2) }
        assertEquals("In range on 2 of 2 days", story(TrendMetric.BALANCE, history).headline)
    }

    @Test
    fun `mornings after days over the range`() {
        // Every other day is over the range.
        fun after(recovery: Double) = history(30) { ago, day ->
            day.copy(load = if (ago % 2 == 0) 80.0 else 50.0, range = 40.0..60.0, recovery = if (ago % 2 == 1) recovery else 70.0)
        }
        fun detail(recovery: Double, period: TrendPeriod, showsScores: Boolean = true) =
            story(TrendMetric.BALANCE, after(recovery), period, showsScores).detail
        assertEquals("After those days your recovery averaged 50. After the others it averaged 70.", detail(50.0, TrendPeriod.MONTH))
        assertEquals("After those days your recovery was lower than after the others.", detail(50.0, TrendPeriod.MONTH, showsScores = false))
        // Neither a rise nor no difference says anything: recovery climbs back by itself.
        assertEquals("Inside it on 15.", detail(70.0, TrendPeriod.MONTH))
        assertEquals("Inside it on 15.", detail(90.0, TrendPeriod.MONTH))
    }

    // Recovery

    @Test
    fun `recovery up, down and steady`() {
        fun now(value: Double, period: TrendPeriod = TrendPeriod.WEEK) = story(
            TrendMetric.RECOVERY, history(60) { ago, day -> day.copy(recovery = if (ago < period.length) value else 60.0) }, period,
        )
        assertEquals(TrendStory("Recovery is up this week", "It averaged 70. In the week before, it was 60."), now(70.0))
        assertEquals("Recovery is down this month", now(50.0, TrendPeriod.MONTH).headline)
        assertEquals(TrendStory("Recovery is steady", "It averaged 60, as in the week before."), now(60.0))
    }

    @Test
    fun `recovery in the first nights`() {
        val learning = history(3) { _, day -> day.copy(slept = 450.0) }
        assertEquals("Learning your usual", story(TrendMetric.RECOVERY, learning).headline)
        val early = history(6) { _, day -> day.copy(recovery = 64.0) }
        assertEquals(TrendStory("Recovery averages 64", "There’s nothing to compare it with yet."), story(TrendMetric.RECOVERY, early))
        assertEquals("Recovery", story(TrendMetric.RECOVERY, early, showsScores = false).headline)
    }

    @Test
    fun `a weekday that stands out over a year`() {
        val year = history(364) { _, day ->
            val isMonday = DayKey.date(day.day)!!.dayOfWeek.value == 1
            day.copy(recovery = if (isMonday) 48.0 else 63.0)
        }
        // In English whatever the phone speaks, like the sentence around it.
        phone.use(Locale.GERMANY)
        assertTrue(story(TrendMetric.RECOVERY, year, TrendPeriod.YEAR).detail!!.endsWith(" Mondays are lowest, 48 on average."))
        assertNull(TrendStories.lowestWeekday(year.days) { 60.0 })
        assertNull(TrendStories.lowestWeekday(year.last(30)) { it.recovery })
    }

    // Load

    @Test
    fun `a week of load`() {
        val hard = history(40) { ago, day -> day.copy(load = if (ago == 5) 90.0 else if (ago < 7) 60.0 else 40.0) }
        assertEquals("A harder week than usual", story(TrendMetric.LOAD, hard).headline)
        assertEquals(
            "Load averaged 65 a day, after 40 in the four weeks before. The hardest day was Saturday, at 90.", story(TrendMetric.LOAD, hard).detail,
        )
        assertEquals("Compared with the four weeks before.", story(TrendMetric.LOAD, hard, showsScores = false).detail)
        val same = history(40) { _, day -> day.copy(load = 40.0) }
        assertEquals("A usual week", story(TrendMetric.LOAD, same).headline)
        assertEquals("Load averages 40 a day", story(TrendMetric.LOAD, history(10) { _, day -> day.copy(load = 40.0) }).headline)
    }

    @Test
    fun `a month and a year of load`() {
        val history = history(364) { ago, day -> day.copy(load = if (ago == 5) 90.0 else if (ago % 2 == 0) 10.0 else 50.0) }
        assertTrue(story(TrendMetric.LOAD, history, TrendPeriod.MONTH).detail.plain()!!.endsWith("The hardest day was 19 Dec, at 90."))
        val year = story(TrendMetric.LOAD, history, TrendPeriod.YEAR)
        assertEquals("Load averages 30 a day", year.headline)
        assertEquals("50 % of your days were easy, with less than half of that. The hardest was 19 Dec, at 90.", year.detail.plain())
        assertEquals("50 % of your days were easy, with less than half of that.", story(TrendMetric.LOAD, history, TrendPeriod.YEAR, false).detail.plain())
        val even = history(364) { _, day -> day.copy(load = 40.0) }
        assertNull(story(TrendMetric.LOAD, even, TrendPeriod.YEAR, showsScores = false).detail)
    }

    // Sleep

    @Test
    fun `nights and what they needed`() {
        fun nights(vararg slept: Double) = history(slept.size) { ago, day -> day.copy(slept = slept[ago], need = 460.0) }
        assertEquals("You slept 7 h and needed 7 h 40 min.", story(TrendMetric.SLEEP, nights(420.0)).detail.plain())
        val mixed = story(TrendMetric.SLEEP, nights(450.0, 360.0, 460.0))
        assertEquals("Enough sleep on 2 of 3 nights", mixed.headline)
        assertEquals("7 h 3 min on average, 35 min short of what you needed.", mixed.detail.plain())
        assertEquals("7 h 40 min on average, which is what you needed.", story(TrendMetric.SLEEP, nights(460.0, 460.0)).detail.plain())
    }

    @Test
    fun `how regular bedtime is`() {
        assertNull(TrendStories.regularity(List(4) { ClockHours(-60.0, 420.0) }))
        assertEquals("You went to bed at much the same time.", TrendStories.regularity(List(7) { ClockHours(-60.0, 420.0) }))
        val moving = List(8) { ClockHours(if (it % 2 == 0) -90.0 else 0.0, 420.0) }
        assertEquals("Your bedtime moved by about 50 min either way.", TrendStories.regularity(moving).plain())
    }

    // Heart rate

    @Test
    fun `resting heart rate with and without HRV`() {
        val both = history(14) { ago, day -> day.copy(restingHR = if (ago < 7) 52.0 else 56.0, hrv = if (ago < 7) 64.0 else 60.0) }
        assertEquals(
            TrendStory("Resting heart rate is down this week", "52 bpm on average, after 56 in the week before. HRV went from 60 to 64 ms."),
            story(TrendMetric.HEART_RATE, both),
        )
        val alone = history(14) { _, day -> day.copy(restingHR = 52.0) }
        assertEquals(TrendStory("Resting heart rate is steady", "52 bpm on average, the same as in the week before."), story(TrendMetric.HEART_RATE, alone))
    }

    // Two values

    @Test
    fun `a link leads with what comes first`() {
        val linked = history(31) { ago, day ->
            day.copy(load = if (ago % 3 == 0) 80.0 + ago else 30.0, recovery = if (ago % 3 == 2) 45.0 + ago % 2 else 70.0 + ago % 2)
        }
        fun link(showsScores: Boolean) =
            TrendStories.link(TrendMeasure.RECOVERY, TrendMeasure.LOAD, TrendPeriod.MONTH, linked, showsScores)
        assertTrue(link(true).startsWith("In the last 30 days, recovery averaged 4"), link(true))
        assertTrue(link(false).contains("recovery was lower after your 9 hardest days"), link(false))
    }

    @Test
    fun `no link where there is none`() {
        val flat = history(30) { ago, day -> day.copy(slept = 400.0 + ago, restingHR = 52.0) }
        fun link(history: TrendHistory) = TrendStories.link(TrendMeasure.SLEEP, TrendMeasure.RESTING_HR, TrendPeriod.WEEK, history, true)
        assertEquals("No clear link between sleep and resting heart rate in the last 30 days.", link(flat))
        assertEquals("A few more days are needed to compare sleep with resting heart rate.", link(TrendHistory(TODAY, flat.last(8))))
        // All nights the same: there is no longest third.
        val equal = history(30) { ago, day -> day.copy(slept = 400.0, restingHR = if (ago > 19) 60.0 else 50.0) }
        assertEquals("No clear link between sleep and resting heart rate in the last 30 days.", link(equal))
    }

    @Test
    fun `what notes did`() {
        fun effect(with: Double) = FactorEffect(JournalFactor.ALCOHOL, with, 60.0, daysWith = 8, daysWithout = 20)
        assertEquals("12 lower, 8 nights", effectWords(effect(48.0), showsScores = true))
        assertEquals("higher, 8 nights", effectWords(effect(66.0), showsScores = false))
        assertEquals("no clear difference, 8 nights", effectWords(effect(61.0), showsScores = true))
    }
}
