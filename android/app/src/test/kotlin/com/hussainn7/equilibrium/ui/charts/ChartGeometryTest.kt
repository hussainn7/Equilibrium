package com.hussainn7.equilibrium.ui.charts

import com.hussainn7.equilibrium.core.model.DayKey
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChartGeometryTest {
    private fun frame(count: Int, width: Float = 345f) = ChartFrame(width, 200f, count, 13f, gutter = 36f, footer = 27f)

    @Test
    fun `a week has equal columns and every point finds its day`() {
        val frame = frame(7)
        assertEquals(frame.right / 7, frame.column)
        for (i in 0..6) assertEquals(i, frame.index(frame.x(i)))
        assertEquals(0, frame.index(-50f))
        assertEquals(6, frame.index(1000f))
    }

    @Test
    fun `longer stretches run from edge to edge and leave room for the last bubble`() {
        for (count in listOf(9, 30, 52, 365)) {
            val frame = frame(count)
            assertTrue(frame.x(0) >= 3f)
            assertTrue(frame.x(count - 1) <= frame.right - 6.9f, "$count")
            for (i in 0 until count) assertEquals(i, frame.index(frame.x(i)), "$count")
        }
    }

    @Test
    fun `a chart without days or without room doesn't break`() {
        assertEquals(0, frame(0).index(10f))
        assertEquals(0, frame(1).index(300f))
        assertTrue(frame(7, width = 20f).column > 0)
    }

    @Test
    fun `scales start and end on a label and have few steps`() {
        for (values in listOf(listOf(52.0, 58.0), listOf(12.0, 95.0), listOf(36.1, 36.4), listOf(400.0, 12_300.0), listOf(55.0), listOf(-0.4, 0.7))) {
            val scale = ChartScale.fitting(values, finest = 0.1)
            assertTrue(scale.ticks.size in 2..4, "$values: ${scale.ticks}")
            assertEquals(scale.low, scale.ticks.first())
            assertEquals(scale.high, scale.ticks.last())
            assertTrue(values.all { it in scale.low..scale.high })
        }
    }

    @Test
    fun `a steady week looks steady`() {
        val scale = ChartScale.fitting(listOf(55.0, 55.0, 56.0))
        assertTrue(scale.high - scale.low >= 4)
    }

    @Test
    fun `the band is always on the scale`() {
        val scale = ChartScale.fitting(listOf(50.0), band = 44.0..62.0)
        assertTrue(scale.low <= 44 && scale.high >= 62)
    }

    @Test
    fun `values off the scale rest on its edge`() {
        val scale = ChartScale.covering(0.0..100.0, step = 50.0)
        assertEquals(listOf(0.0, 50.0, 100.0), scale.ticks)
        assertEquals(1f, scale.position(140.0))
        assertEquals(0f, scale.position(-3.0))
    }

    @Test
    fun `sleep is counted from nothing in steps of four hours`() {
        assertEquals(listOf(0.0, 240.0, 480.0), ChartScale.hours(listOf(410.0)).ticks)
        assertEquals(600.0, ChartScale.hours(listOf(500.0)).high)
        assertEquals(0.0, ChartScale.fromZero(listOf(4_000.0, 12_000.0)).low)
    }

    @Test
    fun `times stay in line across midnight and when the clocks change`() {
        val berlin = ZoneId.of("Europe/Berlin")
        fun night(day: String, bed: String, wake: String) =
            ClockHours.of(day, Instant.parse(bed), Instant.parse(wake), berlin)

        assertEquals(ClockHours(-48.0, 424.0), night("2026-12-24", "2026-12-23T22:12:00Z", "2026-12-24T06:04:00Z"))
        assertEquals(30.0, night("2026-12-24", "2026-12-23T23:30:00Z", "2026-12-24T06:04:00Z").bed)
        // Clocks go back at 3:00 on 25 October 2026.
        assertEquals(ClockHours(-60.0, 420.0), night("2026-10-25", "2026-10-24T21:00:00Z", "2026-10-25T06:00:00Z"))
    }

    @Test
    fun `usual hours need a week`() {
        val night = ClockHours(-30.0, 420.0)
        assertNull(UsualHours.of(List(6) { night }))
        assertEquals(-30.0, assertNotNull(UsualHours.of(List(7) { night })).averageBed)
    }

    @Test
    fun `the last day keeps its label when there is no room for all`() {
        val days = DayKey.last(30, "2026-12-24")
        val labels = endLabels(days) { it.takeLast(5) }
        assertEquals(listOf("12-24", "11-25", "12-09"), labels.map { it.text })
        assertEquals(3, placed(labels, frame(30), isCentred = true) { 40f }.size)
        assertEquals(listOf("12-24", "11-25"), placed(labels, frame(30, width = 160f), isCentred = true) { 40f }.map { it.first.text })
        for ((_, left) in placed(labels, frame(30), isCentred = true) { 40f }) assertTrue(left >= 0 && left + 40 <= frame(30).right)
        assertEquals(1, endLabels(days.take(1)) { it }.size)
    }

    @Test
    fun `months are named where they begin`() {
        val weeks = (0 until 13).map { DayKey.addDays("2026-10-01", it * 7) }
        assertEquals(listOf("2026-11-05", "2026-12-03"), monthLabels(weeks) { it }.map { it.text })
    }

    @Test
    fun `a trend is spoken with its extremes and your usual`() {
        val points = listOf("a" to 50.0, "b" to null, "c" to 58.0, "d" to 52.0)
        assertEquals(
            "Since a. d: 52. Lowest 50, a. Highest 58, c. Your usual is 49 to 55.",
            trendWords(points, { it }, 49.0..55.0, Say::whole),
        )
        assertEquals("No values yet.", trendWords(listOf("a" to null), { it }, null, Say::whole))
        assertEquals("c: 52.", trendWords(listOf("a" to null, "b" to null, "c" to 52.0), { it }, null, Say::whole))
        assertEquals(
            "Since b. c: 52. Lowest 50, b. Highest 52, c.",
            trendWords(listOf("a" to null, "b" to 50.0, "c" to 52.0), { it }, null, Say::whole),
        )
    }

    @Test
    fun `small differences are never minus zero`() {
        assertEquals(Say.number(0.0, 1), Say.signed(-0.04, 1))
        assertEquals("+" + Say.number(0.3, 1), Say.signed(0.3, 1))
        assertEquals("5 min", Say.about(1.0))
    }
}
