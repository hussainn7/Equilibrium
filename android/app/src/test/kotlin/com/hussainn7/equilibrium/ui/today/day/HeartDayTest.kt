package com.hussainn7.equilibrium.ui.today.day

import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.HRSample
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.daysAgo
import com.hussainn7.equilibrium.ui.shell.PhoneSettings
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class HeartDayTest {
    @get:Rule
    val phone = PhoneSettings()

    private fun record(day: String, vararg samples: Pair<Int, Double>): DayRecord {
        val midnight = DayKey.startOfDay(day)!!
        return DayRecord(day, hrSamples = samples.map { (minute, bpm) -> HRSample(midnight.plusSeconds(minute * 60L), bpm) })
    }

    @Test
    fun `every ten minutes keep their lowest and highest value`() {
        val day = HeartDay.of(record(TODAY, 0 to 60.0, 9 to 72.0, 10 to 90.0, 1439 to 55.0, 1440 to 200.0, -1 to 200.0), usual = null)
        assertEquals(144, day.lines.size)
        assertEquals(HeartDay.Line(60.0, 72.0), day.lines[0])
        assertEquals(HeartDay.Line(90.0, 90.0), day.lines[1])
        assertEquals(HeartDay.Line(55.0, 55.0), day.lines[143])
        assertEquals(90.0, day.peak)
        assertEquals(55.0, day.lowest)
        assertEquals(1440.0, day.lastMinute)
    }

    @Test
    fun `any place on the chart belongs to a line`() {
        assertEquals(0, HeartDay.Empty.index(-0.2f))
        assertEquals(72, HeartDay.Empty.index(0.5f))
        assertEquals(143, HeartDay.Empty.index(1f))
        assertNull(HeartDay.of(record(TODAY), usual = null).peak)
    }

    @Test
    fun `a usual band needs a week of days`() {
        val week = (1..7).map { record(daysAgo(it), 600 to 70.0, 610 to 80.0) }
        assertNull(HeartBand.of(week.drop(1) + record(daysAgo(9))), "A day without samples does not count")
        assertNotNull(HeartBand.of(week))
    }

    @Test
    fun `the band leaves out the odd days and hours most days have nothing for`() {
        val days = (1..10).map { record(daysAgo(it), 600 to 70.0, 610 to 80.0) } + record(daysAgo(11), 600 to 40.0, 610 to 190.0, 900 to 100.0)
        val band = HeartBand.of(days)!!
        assertEquals(48, band.parts.size)
        assertEquals(HeartDay.Line(70.0, 80.0), band.parts[20])
        assertNull(band.parts[30])
        assertNull(band.parts[21])
    }

    @Test
    fun `the band has soft edges`() {
        val days = (1..7).map { record(daysAgo(it), 600 to 60.0, 630 to 100.0) }
        val parts = HeartBand.of(days)!!.parts
        assertEquals(75.0, parts[20]!!.high)
        assertEquals(85.0, parts[21]!!.high)
    }
}
