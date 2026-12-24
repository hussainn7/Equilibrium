package com.hussainn7.equilibrium.ui.today.day

import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.JournalEntry
import com.hussainn7.equilibrium.core.model.JournalFactor
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.daysAgo
import com.hussainn7.equilibrium.ui.shell.PhoneSettings
import org.junit.Rule
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MomentsTest {
    @get:Rule
    val phone = PhoneSettings()

    private fun at(day: String, hour: Int) = DayKey.startOfDay(day)!!.plusSeconds(hour * 3600L)

    @Test
    fun `a moment names its day unless it was today`() {
        assertEquals("07:00", moment(at(TODAY, 7), TODAY))
        assertEquals("yesterday 23:00", moment(at(daysAgo(1), 23), TODAY))
        assertTrue(moment(at(daysAgo(2), 9), TODAY).endsWith(" 09:00"))
    }

    @Test
    fun `hours follow the clock of the phone`() {
        assertEquals("06", hourLabel(6))
        assertEquals("24", hourLabel(24))
        phone.use(Locale.US, is24Hour = false)
        assertEquals("6 AM", hourLabel(6))
        assertEquals("12 AM", hourLabel(24))
    }

    @Test
    fun `numbers stay with their units`() {
        assertEquals("Sleep 7 h 40 min, 13 % more than 5 days", "Sleep 7 h 40 min, 13 % more than 5 days".keepingUnits)
        assertEquals("48 ms at 6 hours", "48 ms at 6 hours".keepingUnits)
    }

    @Test
    fun `the evening question offers the usual suspects and what was picked elsewhere`() {
        val common = offered(null)
        assertEquals(4, common.size)
        assertEquals(common, offered(JournalEntry(TODAY, setOf(JournalFactor.ALCOHOL))))
        assertEquals(common + JournalFactor.MEDITATION, offered(JournalEntry(TODAY, setOf(JournalFactor.MEDITATION))))
    }
}
