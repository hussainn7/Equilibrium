package com.hussainn7.equilibrium.ui.today.day

import com.hussainn7.equilibrium.core.engine.BalanceResult
import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.LoadTrend
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.days
import com.hussainn7.equilibrium.ui.ordinary
import com.hussainn7.equilibrium.ui.shell.PhoneSettings
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BalanceWordsTest {
    @get:Rule
    val phone = PhoneSettings()

    private val settled = days(30).getValue(TODAY)

    private fun words(day: DaySummary, isToday: Boolean = true, isEvening: Boolean = false, showsNumbers: Boolean = true) =
        BalanceWords(day, isToday, isEvening, showsNumbers)

    private fun balance(state: BalanceState, load: Double, typical: Double? = 40.0, low: Double = 45.0, trend: LoadTrend? = LoadTrend.STEADY) =
        settled.copy(balance = BalanceResult(state, load, low, low + 18, typical, weekRatio = 1.1, trend))

    private fun DaySummary.recovered(score: Int) = copy(recovery = recovery!!.copy(score = score))

    @Test
    fun `the verdict follows the range and the time of day`() {
        assertEquals("Past today’s range", words(balance(BalanceState.OVER, 80.0)).verdict)
        assertEquals("Inside that day’s range", words(balance(BalanceState.BALANCED, 50.0), isToday = false).verdict)
        assertEquals("Room for more today", words(balance(BalanceState.ROOM, 10.0)).verdict)
        assertEquals("An easy day", words(balance(BalanceState.ROOM, 10.0), isEvening = true).verdict)
        assertEquals("Just short of today’s range", words(balance(BalanceState.ROOM, 42.0), isEvening = true).verdict)
        assertEquals("An easy day", words(balance(BalanceState.ROOM, 10.0), isToday = false).verdict)
    }

    @Test
    fun `without a night there is no range`() {
        val day = days(30, today = ordinary(TODAY).copy(sleepSessions = emptyList(), hrv = null, restingHR = null)).getValue(TODAY)
        assertEquals("No range yet today", words(day).verdict)
        assertEquals("No range today", words(day, isEvening = true).verdict)
        assertEquals("No range that day", words(day, isToday = false).verdict)
        assertEquals("The range comes from your recovery, and that needs a night with your band on.", words(day).reason)
    }

    @Test
    fun `the first nights are an estimate`() {
        val day = days(2).getValue(TODAY)
        assertEquals("Learning your usual", words(day).verdict)
        assertEquals("The range is a first estimate. It gets personal after a few more nights.", words(day).reason)
    }

    @Test
    fun `the reason names where the range sits`() {
        val above = balance(BalanceState.ROOM, 10.0, typical = 40.0, low = 45.0).recovered(80)
        assertEquals("You recovered well, so today’s range sits above a typical day.", words(above).reason)
        val below = balance(BalanceState.ROOM, 10.0, typical = 40.0, low = 10.0).recovered(30)
        assertEquals("Your recovery was low, so that day’s range sat below a typical day.", words(below, isToday = false).reason)
        val around = balance(BalanceState.ROOM, 10.0, typical = 40.0, low = 30.0).recovered(55)
        assertEquals("You recovered fairly well, so today’s range sits around a typical day.", words(around).reason)
    }

    @Test
    fun `hidden scores leave no number in the sentences`() {
        val day = balance(BalanceState.BALANCED, 50.0)
        assertTrue(words(day).trend!!.sentence.endsWith("Your load averaged 44 over the 7 days before today, and 40 over 28 days."))
        val hidden = words(day, showsNumbers = false)
        assertEquals("It is much like your last four weeks.", hidden.trend!!.sentence)
        assertFalse(hidden.method.drop(1).any { sentence -> sentence.replace("28 days", "").any(Char::isDigit) })
    }

    @Test
    fun `no trend without earlier weeks`() {
        assertNull(words(balance(BalanceState.BALANCED, 50.0, trend = null)).trend)
        assertNull(words(balance(BalanceState.BALANCED, 50.0, typical = null)).trend)
    }
}
