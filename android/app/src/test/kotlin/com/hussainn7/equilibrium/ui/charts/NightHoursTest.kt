package com.hussainn7.equilibrium.ui.charts

import com.hussainn7.equilibrium.ui.shell.PhoneSettings
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.test.assertEquals

class NightHoursTest {
    @get:Rule val phone = PhoneSettings()

    private fun hours(start: String, end: String) =
        oddHours(Instant.parse(start), Instant.parse(end), ZoneId.of("Europe/Berlin")).map { it.hour }

    @Test
    fun `odd hours between bed and wake`() {
        assertEquals(listOf(23, 1, 3, 5), hours("2026-12-23T21:24:00Z", "2026-12-24T05:21:00Z"))
        assertEquals(emptyList(), hours("2026-12-24T13:10:00Z", "2026-12-24T13:50:00Z"))
        assertEquals(emptyList(), hours("2026-12-24T13:10:00Z", "2026-12-24T13:10:00Z"))
    }

    @Test
    fun `hours stay full hours when the clocks change`() {
        // Back at 3:00 on 25 October, forward at 2:00 on 29 March.
        assertEquals(listOf(23, 1, 3, 5), hours("2026-10-24T20:30:00Z", "2026-10-25T05:30:00Z"))
        assertEquals(listOf(23, 1, 3, 5), hours("2026-03-28T21:30:00Z", "2026-03-29T04:30:00Z"))
    }

    @Test
    fun `times follow the clock of the phone`() {
        assertEquals("23:12", ClockHours.time(-48.0))
        assertEquals("23:00", ClockHours.axis(-60.0))
        phone.use(Locale.US, is24Hour = false)
        assertEquals("11:12 PM", ClockHours.time(-48.0))
        assertEquals("11 PM", ClockHours.axis(-60.0))
        assertEquals("12:19 AM", ClockHours.time(19.0))
    }

    @Test
    fun `lengths in tables keep their two digits`() {
        assertEquals(listOf("0 min", "59 min", "1 h 00", "7 h 05"), listOf(0.2, 59.4, 59.6, 425.0).map { it.shortDuration })
    }
}
