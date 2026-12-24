package com.hussainn7.equilibrium.ui.today.night

import com.hussainn7.equilibrium.core.engine.Vital
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.before
import com.hussainn7.equilibrium.ui.days
import com.hussainn7.equilibrium.ui.daysAgo
import com.hussainn7.equilibrium.ui.night
import com.hussainn7.equilibrium.ui.ordinary
import com.hussainn7.equilibrium.ui.shell.PhoneSettings
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecoveryStoryTest {
    @get:Rule val phone = PhoneSettings()

    private fun story(past: Int, today: DayRecord?, isToday: Boolean = true): RecoveryStory {
        val all = days(past, today)
        return RecoveryStory(TODAY, all[TODAY], all.before(), isToday)
    }

    private val usual = ordinary(TODAY)

    @Test
    fun `without a night`() {
        assertEquals("No recovery yet", story(20, null).verdict)
        assertEquals("It shows up here once your band has sent last night.", story(20, null).reason)
        assertEquals("Your band didn’t record this night.", story(20, null, isToday = false).reason)
        val onlySleep = story(20, usual.copy(hrv = null, restingHR = null))
        assertEquals("Your sleep is in, but no resting heart rate came with it.", onlySleep.reason)
        assertTrue(onlySleep.movers.isEmpty())
    }

    @Test
    fun `first nights`() {
        val story = story(2, usual)
        assertEquals("Learning your usual", story.verdict)
        assertEquals("Night 3 of 5. Recovery compares you with yourself, so it needs a few nights first.", story.reason)
        assertNull(story.usual)
        assertTrue(story.points.all { it.second == null })
        assertEquals("learning your usual", story.movers.first { it.vital == Vital.HRV }.comparison)
    }

    @Test
    fun `what counted most`() {
        assertEquals("Your HRV did most of the work.", story(20, usual.copy(hrv = 75.0)).reason)
        assertEquals("A low HRV held it back most.", story(20, usual.copy(hrv = 45.0)).reason)
        assertEquals("A raised resting heart rate held it back most.", story(20, usual.copy(restingHR = 62.0)).reason)
        val short = story(20, usual.copy(sleepSessions = listOf(night(TODAY, wake = "02:00", asleep = 180.0))))
        assertEquals("A short night held it back most.", short.reason)
    }

    @Test
    fun `movers are in order and lead right when they lift`() {
        val movers = story(20, usual.copy(hrv = 45.0, restingHR = 52.0)).movers
        assertEquals(Vital.HRV, movers.first().vital)
        assertEquals("45 ms", movers.first().value)
        assertEquals("usual 60", movers.first().comparison)
        assertEquals("Lowered recovery", movers.first().effect)
        assertTrue(movers.first().place!! < 0.5f)
        assertTrue(movers.first { it.vital == Vital.RESTING_HR }.place!! > 0.5f)
        assertEquals("0.0 °C", movers.first { it.vital == Vital.SKIN_TEMP }.value)
    }

    @Test
    fun `blood oxygen shows up only when it took something off`() {
        assertTrue(story(20, usual).movers.none { it.vital == Vital.SPO2 })
        val low = story(20, usual.copy(spo2 = 89.0)).movers.first { it.vital == Vital.SPO2 }
        assertEquals("89 %", low.value)
        assertEquals("Lowered recovery", low.effect)
    }

    @Test
    fun `a night without HRV is not a bad night`() {
        val story = story(20, usual.copy(hrv = null, hrvKind = null))
        assertEquals(false, story.result?.usesHRV)
        assertTrue(story.movers.none { it.vital == Vital.HRV })
    }

    @Test
    fun `gaps stay gaps`() {
        val all = days(20) { ago, day -> day.takeIf { ago != 4 } }
        val points = RecoveryStory(TODAY, all[TODAY], all.before(), isToday = true).points
        assertEquals(30, points.size)
        assertNull(points.first { it.first == daysAgo(4) }.second)
        // Five nights to learn, and one missing.
        assertEquals(15, points.count { it.second != null })
    }
}
