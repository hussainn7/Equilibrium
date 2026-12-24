package com.hussainn7.equilibrium.ui.today.day

import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.data.DataSource
import com.hussainn7.equilibrium.data.Settings
import com.hussainn7.equilibrium.data.SyncState
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.days
import com.hussainn7.equilibrium.ui.daysAgo
import com.hussainn7.equilibrium.ui.ordinary
import com.hussainn7.equilibrium.ui.shell.AppState
import com.hussainn7.equilibrium.ui.shell.PhoneSettings
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DayPageTest {
    @get:Rule
    val phone = PhoneSettings()

    private fun app(summaries: Map<String, DaySummary>, isSyncing: Boolean = false, hidesScores: Boolean = false) = AppState(
        Settings(source = DataSource.HEALTH_CONNECT, hideScores = hidesScores), summaries, emptyMap(), SyncState(isSyncing = isSyncing), null, TODAY,
    )

    @Test
    fun `the days on either side skip gaps and end at today`() {
        val app = app(days(10, today = null) { ago, day -> day.takeIf { ago != 3 && ago != 4 } })
        val past = DayPage.of(app, daysAgo(5), hour = 9)
        assertEquals(daysAgo(6), past.before)
        assertEquals(daysAgo(2), past.after)
        assertNull(DayPage.of(app, daysAgo(10), hour = 9).before)
        assertEquals(TODAY, DayPage.of(app, daysAgo(1), hour = 9).after, "Today can always be reached, also without data")
        assertNull(DayPage.of(app, TODAY, hour = 9).after, "Nothing lies after today")
    }

    @Test
    fun `the week has seven days, also where some are missing`() {
        val week = DayPage.of(app(days(3)), TODAY, hour = 9).week
        assertEquals((6 downTo 0).map(::daysAgo), week.map { it.key })
        assertEquals(listOf(true, true, true, false), week.take(4).map { it.day == null })
        assertNull(week.first().reading.load)
    }

    @Test
    fun `a missing night is awaited in the morning and settled in the evening`() {
        val app = app(days(20, today = null))
        assertEquals("Waiting for last night", DayPage.of(app, TODAY, hour = 8).brief.headline)
        assertTrue(DayPage.of(app, TODAY, hour = 8).isWaiting)
        assertEquals("No data yet today", DayPage.of(app, TODAY, hour = 21).brief.headline)
        assertFalse(DayPage.of(app, TODAY, hour = 21).isWaiting)

        val worn = app(days(20, today = ordinary(TODAY).copy(sleepSessions = emptyList(), hrv = null, restingHR = null)))
        assertEquals("No night recorded", DayPage.of(worn, TODAY, hour = 21).brief.headline)
        assertFalse(DayPage.of(worn, daysAgo(1), hour = 21).isEvening, "A past day has no evening")
    }

    @Test
    fun `an app without data says whether it is reading`() {
        assertEquals("Reading your days", DayPage.of(app(emptyMap(), isSyncing = true), TODAY, hour = 9).brief.headline)
        assertEquals("Nothing here yet", DayPage.of(app(emptyMap()), TODAY, hour = 9).brief.headline)
    }

    @Test
    fun `hidden scores leave no number in what suits today`() {
        fun action(hidesScores: Boolean) = DayPage.of(app(days(30), hidesScores = hidesScores), TODAY, hour = 9).brief.action!!
        assertTrue(action(hidesScores = false).any(Char::isDigit))
        assertTrue(action(hidesScores = true).none(Char::isDigit))
    }

    @Test
    fun `nothing is explained while the usual is being learned`() {
        assertFalse(DayPage.of(app(days(2)), TODAY, hour = 9).isExplainable)
        assertNull(DayPage.of(app(days(2)), TODAY, hour = 9).action)
        assertTrue(DayPage.of(app(days(30)), TODAY, hour = 9).isExplainable)
        assertNotNull(DayPage.of(app(days(30)), TODAY, hour = 9).usualRecovery)
    }
}
