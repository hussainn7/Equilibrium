package com.hussainn7.equilibrium.ui.trends

import com.hussainn7.equilibrium.core.engine.Vital
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.HRVKind
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.charts.ChartReading
import com.hussainn7.equilibrium.ui.charts.ClockHours
import com.hussainn7.equilibrium.ui.charts.Usual
import com.hussainn7.equilibrium.ui.days
import com.hussainn7.equilibrium.ui.daysAgo
import com.hussainn7.equilibrium.ui.shell.PhoneSettings
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrendHistoryTest {
    @get:Rule val phone = PhoneSettings()

    @Test
    fun `days without data keep their place`() {
        val history = TrendHistory.of(days(10) { ago, day -> day.takeIf { ago != 4 } }, TODAY)
        assertEquals(11, history.days.size)
        assertEquals(TrendDay(daysAgo(4)), history.days.first { it.day == daysAgo(4) })
        assertEquals(30, history.last(30).size)
        assertEquals(daysAgo(29), history.last(30).first().day)
        assertNull(history.last(30).first().slept)
    }

    @Test
    fun `an empty store`() {
        val history = TrendHistory.of(emptyMap(), TODAY)
        assertEquals(listOf(TrendDay(TODAY)), history.days)
        assertEquals(13, history.weeks.size)
        assertFalse(TrendPage(TrendMetric.BALANCE, TrendPeriod.YEAR, null, history, showsScores = true).hasChart)
    }

    @Test
    fun `at most a year`() {
        val history = history(500) { _, day -> day.copy(restingHR = 52.0) }
        assertEquals(52, history.weeks.size)
        assertEquals(364, TrendHistory.of(days(400), TODAY).days.size)
    }

    @Test
    fun `only the current kind of HRV counts`() {
        val history = TrendHistory.of(days(10) { ago, day -> if (ago > 5) day.copy(hrvKind = HRVKind.SDNN) else day }, TODAY)
        assertEquals(6, history.days.count { it.hrv != null })
    }

    @Test
    fun `a vital has the same usual as on its own page`() {
        fun change(ago: Int, day: DayRecord) = day.copy(hrv = 50.0 + ago % 5 * 5)
        val summaries = days(30, change = ::change)
        val vital = summaries.getValue(TODAY).vital(Vital.HRV)!!
        assertEquals(Usual(vital.normal!!, vital.low!!..vital.high!!), TrendHistory.of(summaries, TODAY).usual(TrendMeasure.HRV))
        // Before last night is in, yesterday's still holds.
        val unmeasured = days(30, today = DayRecord(TODAY), change = ::change)
        assertNotNull(TrendHistory.of(unmeasured, TODAY).usual(TrendMeasure.HRV))
        assertNull(TrendHistory.of(days(2), TODAY).usual(TrendMeasure.HRV))
    }

    @Test
    fun `a week needs three values, fitness one`() {
        val week = List(7) { TrendDay(daysAgo(6 - it), restingHR = if (it < 2) 50.0 else null, vo2Max = if (it == 3) 44.0 else null) }
        val average = TrendDay.average(week)
        assertEquals(daysAgo(6), average.day)
        assertNull(average.restingHR)
        assertEquals(44.0, average.vo2Max)
        assertEquals(50.0, TrendDay.average(week.map { it.copy(restingHR = 50.0) }).restingHR)
    }

    @Test
    fun `an unfinished day doesn't pull its week down`() {
        val history = history(21) { ago, day -> day.copy(steps = if (ago == 0) 100.0 else 8000.0, load = if (ago == 0) 2.0 else 40.0) }
        assertEquals(8000.0, history.weeks.last().steps)
        assertEquals(40.0, history.weeks.last().load)
    }

    // Page

    private fun page(metric: TrendMetric, period: TrendPeriod = TrendPeriod.WEEK, comparison: TrendMeasure? = null, showsScores: Boolean = true) =
        TrendPage(metric, period, comparison, TrendHistory.of(days(60), TODAY), showsScores)

    @Test
    fun `what a finger reads`() {
        val page = page(TrendMetric.SLEEP)
        assertEquals(ChartReading("Today", "7 h 40"), page.reading(TODAY) { page.text(TrendMeasure.SLEEP, it) })
        assertEquals(ChartReading("Sun 20 Dec", "No data"), page.reading(daysAgo(4)) { null })
        assertNull(page.reading(null) { "" })
        assertNull(page.reading(daysAgo(20)) { "" })
    }

    @Test
    fun `hidden scores become words`() {
        val page = page(TrendMetric.LOAD, showsScores = false)
        fun words(load: Double?, range: ClosedFloatingPointRange<Double>?) = page.text(TrendMeasure.LOAD, TrendDay(TODAY, load = load, range = range))
        assertEquals("Over", words(70.0, 40.0..60.0))
        assertEquals("Under", words(20.0, 40.0..60.0))
        assertEquals("In range", words(60.3, 40.0..60.0))
        assertEquals("No range", words(20.0, null))
        assertNull(words(null, null))
        assertEquals("Medium", page.text(TrendMeasure.RECOVERY, TrendDay(TODAY, recovery = 50.0)))
        assertEquals(listOf("Easy", "", "Hard"), listOf(0.0, 50.0, 100.0).map { page.axis(TrendMeasure.LOAD, it) })
        assertEquals("", page.idle(TrendMeasure.LOAD))
        assertEquals("Usual 7 h 40", page.idle(TrendMeasure.SLEEP))
    }

    @Test
    fun `comparisons need something to compare`() {
        assertEquals(listOf(TrendMeasure.SLEEP, TrendMeasure.LOAD), page(TrendMetric.RECOVERY).comparisons)
        assertNull(page(TrendMetric.RECOVERY, comparison = TrendMeasure.HRV).comparison)
        assertNotNull(page(TrendMetric.RECOVERY, comparison = TrendMeasure.SLEEP).link)
        assertNull(page(TrendMetric.RECOVERY).link)
    }

    @Test
    fun `a year has no usual`() {
        val page = page(TrendMetric.SLEEP, TrendPeriod.YEAR)
        assertNull(page.usualHours)
        assertEquals("Weekly averages", page.idle(TrendMeasure.SLEEP))
        assertTrue(page.usual.isEmpty())
        assertEquals(7, page.span)
        assertEquals(ClockHours(-60.0, 420.0), page.nights.last().second)
    }
}
