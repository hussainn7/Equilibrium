package com.hussainn7.equilibrium.ui.today.night

import com.hussainn7.equilibrium.core.engine.Vital
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.HRVKind
import com.hussainn7.equilibrium.data.DataSource
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.days
import com.hussainn7.equilibrium.ui.ordinary
import com.hussainn7.equilibrium.ui.shell.PhoneSettings
import org.junit.Rule
import org.junit.Test
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class VitalWordsTest {
    @get:Rule val phone = PhoneSettings()

    private val usual = ordinary(TODAY)
    private fun vitals(past: Int, today: DayRecord) = days(past, today).getValue(TODAY)

    @Test
    fun `values with their unit`() {
        assertEquals("64 ms", Vital.HRV.text(64.4, null))
        assertEquals("14.2 a min", Vital.RESPIRATORY_RATE.text(14.21, null))
        assertEquals("+0.3 °C", Vital.SKIN_TEMP.text(33.9, 33.6))
        assertEquals("0.0 °C", Vital.SKIN_TEMP.text(33.58, 33.6))
        assertNull(Vital.SKIN_TEMP.text(33.9, null))
        assertEquals("within 0.5 °C", Vital.SKIN_TEMP.rangeText(33.1, 34.1))
        assertEquals("49–66", Vital.HRV.rangeText(49.2, 65.8))
        phone.use(Locale.GERMANY)
        assertEquals("14,2 a min", Vital.RESPIRATORY_RATE.text(14.21, null))
    }

    @Test
    fun `a night in one sentence`() {
        fun words(day: DayRecord, past: Int = 20) = vitals(past, day).let { vitalsVerdict(it.vitals) to vitalsReason(it, isToday = true) }
        assertEquals("All five usual" to "Measured while you slept, against your own last 30 nights.", words(usual))
        assertEquals("One value on one night happens often. It means little on its own.", words(usual.copy(restingHR = 60.0)).second)
        assertEquals("That is often a sign of a rested body.", words(usual.copy(restingHR = 48.0)).second)
        assertEquals(
            "A short night, alcohol, heat or feeling run-down can do that. Take it easy and see how the next night looks.",
            words(usual.copy(restingHR = 60.0, respiratoryRate = 17.0)).second,
        )
        assertEquals("Learning your usual" to "Your usual takes five nights. Until then you see what was measured.", words(usual, past = 3))
        assertEquals(
            "No vitals for this night" to "They are measured while you sleep and show up once your band has synced.", words(DayRecord(TODAY)),
        )
        assertEquals("They are measured while you sleep with the band on.", vitalsReason(null, isToday = false))
    }

    @Test
    fun `outside the range, good or not`() {
        val reading = { day: DayRecord, vital: Vital -> assertNotNull(vitals(20, day).vital(vital)) }
        assertEquals("Above your usual", reading(usual.copy(hrv = 80.0), Vital.HRV).verdict)
        assertEquals("That is often a sign of a rested body.", vitalReason(reading(usual.copy(hrv = 80.0), Vital.HRV)))
        assertEquals("One night means little. Several in a row are worth noticing.", vitalReason(reading(usual.copy(hrv = 40.0), Vital.HRV)))
        assertEquals("Warmer than usual", reading(usual.copy(skinTemp = 34.9), Vital.SKIN_TEMP).verdict)
        assertEquals("Not measured", reading(usual.copy(spo2 = null), Vital.SPO2).verdict)
    }

    @Test
    fun `why a value is missing`() {
        assertEquals(
            "Fitbit doesn’t pass this on to Health Connect, so it can’t be shown here.",
            MissingWords.vital(Vital.SPO2, DataSource.HEALTH_CONNECT),
        )
        assertEquals(
            "Your band didn’t send this for the night. It needs a few hours of sleep with the band on.",
            MissingWords.vital(Vital.SPO2, DataSource.DEMO),
        )
    }

    @Test
    fun `skin temperature is drawn from this night's usual`() {
        val all = days(20, usual.copy(skinTemp = 34.0))
        val story = VitalStory(Vital.SKIN_TEMP, TODAY, all::get)
        assertEquals(0.4, assertNotNull(story.value), 1e-9)
        assertEquals("+0.4 °C", story.labelWithUnit(story.points.last().second!!))
        assertEquals(-0.5, assertNotNull(story.usual).start, 1e-9)

        val first = VitalStory(Vital.SKIN_TEMP, TODAY, days(0)::get)
        assertNull(first.value)
        assertNull(first.points.last().second)
    }

    @Test
    fun `two kinds of HRV never share a line`() {
        val all = days(20) { ago, day -> if (ago > 10) day.copy(hrvKind = HRVKind.SDNN) else day }
        assertEquals(11, VitalStory(Vital.HRV, TODAY, all::get).points.count { it.second != null })
    }

    @Test
    fun `blood oxygen ends at 100`() {
        assertEquals(listOf(95.0, 100.0), VitalStory(Vital.SPO2, TODAY, days(20)::get).scale?.ticks)
        assertEquals(85.0, VitalStory(Vital.SPO2, TODAY, days(20, usual.copy(spo2 = 88.0))::get).scale?.low)
        assertNull(VitalStory(Vital.HRV, TODAY, days(20)::get).scale)
    }
}
