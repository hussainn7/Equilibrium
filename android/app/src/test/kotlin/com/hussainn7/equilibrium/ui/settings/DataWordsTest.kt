package com.hussainn7.equilibrium.ui.settings

import com.hussainn7.equilibrium.core.data.SyncLogEntry
import com.hussainn7.equilibrium.core.data.SyncMetric
import com.hussainn7.equilibrium.core.data.SyncProgress
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.daysAgo
import com.hussainn7.equilibrium.ui.ordinary
import com.hussainn7.equilibrium.ui.settings.data.FoundData
import com.hussainn7.equilibrium.ui.settings.data.amount
import com.hussainn7.equilibrium.ui.settings.data.moment
import com.hussainn7.equilibrium.ui.settings.data.outcome
import com.hussainn7.equilibrium.ui.settings.data.progressWords
import com.hussainn7.equilibrium.ui.settings.data.refusedWords
import com.hussainn7.equilibrium.ui.settings.files.addedWords
import com.hussainn7.equilibrium.ui.settings.files.goes
import com.hussainn7.equilibrium.ui.shell.PhoneSettings
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DataWordsTest {
    @get:Rule
    val phone = PhoneSettings()

    private fun FoundData.kind(metric: SyncMetric) = kinds.single { it.metric == metric }

    @Test
    fun `counting keeps to the last 90 days`() {
        val days = listOf(ordinary(TODAY), ordinary(daysAgo(89)), ordinary(daysAgo(90)), DayRecord(daysAgo(1), steps = 12)).associateBy { it.date }
        val found = FoundData.count(days, TODAY)
        assertEquals(2, found.nights)
        assertEquals(3, found.kind(SyncMetric.STEPS).days)
        assertEquals(TODAY, found.kind(SyncMetric.STEPS).latest)
        assertFalse(found.isEmpty)
        assertTrue(FoundData.count(emptyMap(), TODAY).isEmpty)
    }

    @Test
    fun `heart rate counts on old days that only keep its zones`() {
        val days = listOf(DayRecord(daysAgo(60), zoneMinutes = listOf(1.0, 0.0, 0.0, 0.0, 0.0))).associateBy { it.date }
        assertEquals(1, FoundData.count(days, TODAY).kind(SyncMetric.HEART_RATE).days)
    }

    @Test
    fun `an amount says when a kind stopped arriving`() {
        fun words(metric: SyncMetric, days: Int, latest: String?, isShared: Boolean = true) =
            amount(FoundData.Kind(metric, days, latest), TODAY, isShared)
        assertEquals("1 night", words(SyncMetric.SLEEP, 1, TODAY))
        assertEquals("12 days", words(SyncMetric.STEPS, 12, daysAgo(2)))
        assertEquals("12 nights, last on Sat 19 Dec", words(SyncMetric.HRV, 12, daysAgo(5)))
        // Nobody works out every day.
        assertEquals("3 days", words(SyncMetric.WORKOUTS, 3, daysAgo(9)))
        assertEquals("none yet", words(SyncMetric.SPO2, 0, null))
        assertEquals("not shared", words(SyncMetric.SPO2, 0, null, isShared = false))
        assertEquals("12 days, no longer shared", words(SyncMetric.STEPS, 12, TODAY, isShared = false))
    }

    @Test
    fun `what was left out is named with what it means`() {
        assertNull(refusedWords(emptyList()))
        assertEquals("Equilibrium can’t read your sleep. Without sleep there is no recovery and no range for the day.", refusedWords(listOf(SyncMetric.SLEEP)))
        assertContains(refusedWords(listOf(SyncMetric.HRV, SyncMetric.STEPS))!!, "HRV and steps. The scores work without them")
    }

    @Test
    fun `a sync says how far it is and how it went`() {
        assertEquals("Starting", progressWords(null))
        assertEquals("4 of 12 kinds of data read. Last in: resting heart rate", progressWords(SyncProgress(4, 12, SyncMetric.RESTING_HR)))
        assertEquals("1 day read", outcome(SyncLogEntry(SyncMetric.STEPS, SyncLogEntry.Outcome.LOADED, days = 1)))
        assertEquals("not shared", outcome(SyncLogEntry(SyncMetric.STEPS, SyncLogEntry.Outcome.NOT_SHARED)))
        fun at(day: String) = DayKey.startOfDay(day)!!.plusSeconds(7 * 3600 + 600)
        assertEquals("at 07:10", moment(at(TODAY), TODAY))
        assertEquals("yesterday at 07:10", moment(at(daysAgo(1)), TODAY))
        assertEquals("Tue 22 Dec at 07:10", moment(at(daysAgo(2)), TODAY))
    }

    @Test
    fun `a file says what was in it`() {
        assertEquals("Added 90 days and notes on 1 day.", addedWords(90, 1, endedDemo = false))
        assertEquals("Added 1 day. The demo has ended.", addedWords(1, 0, endedDemo = true))
        assertEquals("Added notes on 2 days.", addedWords(0, 2, endedDemo = false))
        assertEquals("There are no days and no notes in this file.", addedWords(0, 0, endedDemo = true))
        assertEquals("90 days of data and their scores", goes(90, 0).first())
    }
}
