package com.hussainn7.equilibrium.ui.today.day

import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.days
import com.hussainn7.equilibrium.ui.daysAgo
import com.hussainn7.equilibrium.ui.shell.PhoneSettings
import org.junit.Rule
import java.time.DayOfWeek
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PickerMonthTest {
    @get:Rule
    val phone = PhoneSettings()

    private fun PickerMonth.day(number: Int) = weeks.flatten().filterNotNull().single { it.number == number }

    @Test
    fun `months run from the first day with data to today`() {
        assertEquals(listOf("2026-10", "2026-11", "2026-12"), PickerMonth.all(days(60), TODAY, DayOfWeek.MONDAY).map { it.id })
        assertEquals(listOf("2026-12"), PickerMonth.all(emptyMap(), TODAY, DayOfWeek.MONDAY).map { it.id })
    }

    @Test
    fun `only today and days with data can be picked`() {
        val december = PickerMonth.all(days(5, today = null) { ago, day -> day.takeIf { ago != 2 } }, TODAY, DayOfWeek.MONDAY).single()
        assertTrue(december.day(24).isAvailable, "Today, although nothing has arrived")
        assertTrue(december.day(23).isAvailable)
        assertFalse(december.day(22).isAvailable, daysAgo(2))
        assertFalse(december.day(18).isAvailable)
        assertFalse(december.day(25).isAvailable, "Tomorrow")
    }

    @Test
    fun `weeks begin on the day the phone says`() {
        // 1 December 2026 is a Tuesday.
        val places = mapOf(DayOfWeek.MONDAY to 1, DayOfWeek.SUNDAY to 2, DayOfWeek.SATURDAY to 3)
        for ((first, lead) in places) {
            val weeks = PickerMonth.all(emptyMap(), TODAY, first).single().weeks
            assertEquals(lead, weeks.first().indexOfFirst { it != null })
            assertTrue(weeks.all { it.size == 7 })
            assertEquals((1..31).toList(), weeks.flatten().mapNotNull { it?.number })
        }
    }

    @Test
    fun `the first nights are not judged`() {
        assertNull(PickerMonth.all(days(2), TODAY, DayOfWeek.MONDAY).single().day(24).level)
        assertNotNull(PickerMonth.all(days(30), TODAY, DayOfWeek.MONDAY).last().day(24).level)
    }

    @Test
    fun `a load right at the edge is drawn where its word says`() {
        fun level(load: Double): Double {
            val days = days(30)
            val day = days.getValue(TODAY)
            val changed = day.copy(balance = day.balance.copy(load = load, targetLow = 55.9, targetHigh = 73.9))
            return PickerMonth.all(days + (TODAY to changed), TODAY, DayOfWeek.MONDAY).last().day(24).level!!
        }
        assertEquals(1.0, level(74.3))
        assertEquals(-1.0, level(55.5))
        assertTrue(level(74.6) > 1)
        assertTrue(level(55.4) < -1)
    }

    @Test
    fun `a bubble is clearly inside or outside the band`() {
        val half = 6f
        for (level in listOf(-1.0, -0.4, 0.0, 1.0)) assertTrue(abs(bubbleOffset(level, half)) <= half - 4)
        for (level in listOf(-9.0, -1.01, 1.01, 9.0)) assertTrue(abs(bubbleOffset(level, half)) >= half + 4)
        assertEquals(bubbleOffset(4.0, half), bubbleOffset(40.0, half), "Far out is far enough")
    }
}
