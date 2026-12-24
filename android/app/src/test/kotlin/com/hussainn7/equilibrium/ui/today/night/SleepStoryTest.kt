package com.hussainn7.equilibrium.ui.today.night

import com.hussainn7.equilibrium.core.model.SleepSession
import com.hussainn7.equilibrium.core.model.SleepStage
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.before
import com.hussainn7.equilibrium.ui.charts.ChartReading
import com.hussainn7.equilibrium.ui.charts.ClockHours
import com.hussainn7.equilibrium.ui.charts.UsualHours
import com.hussainn7.equilibrium.ui.days
import com.hussainn7.equilibrium.ui.daysAgo
import com.hussainn7.equilibrium.ui.night
import com.hussainn7.equilibrium.ui.ordinary
import com.hussainn7.equilibrium.ui.shell.PhoneSettings
import org.junit.Rule
import org.junit.Test
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SleepStoryTest {
    @get:Rule val phone = PhoneSettings()

    private fun story(past: Int, vararg sessions: SleepSession, isToday: Boolean = true): SleepStory {
        val all = days(past, ordinary(TODAY).copy(sleepSessions = sessions.toList()))
        return SleepStory(TODAY, all[TODAY], all.before(), isToday)
    }

    @Test
    fun `nothing recorded`() {
        val today = SleepStory(TODAY, null, emptyList(), isToday = true)
        assertEquals("No sleep recorded", today.verdict)
        assertEquals("Last night shows up here once your band has synced.", today.reason)
        assertEquals("Your band didn’t record this night.", story(20, isToday = false).reason)
        assertNull(today.slept)
        assertTrue(today.stages.isEmpty())
        assertEquals(14, today.nights.size)
        assertTrue(today.nights.all { it.second == null })
    }

    @Test
    fun `the first night has nothing to compare with`() {
        val story = story(0, night(TODAY))
        assertEquals("You slept enough", story.verdict)
        assertEquals("All the sleep you needed.", story.reason)
        assertNull(story.usualHours)
        assertNull(story.hoursNote)
        assertTrue(story.stages.all { it.usual == null && it.range == null })
    }

    @Test
    fun `enough sleep next to nights that are all the same`() {
        val story = story(20, night(TODAY))
        assertEquals("About as long as most of your nights.", story.reason)
        assertEquals("Both inside your usual hours.", story.hoursNote)
        // Always 80 minutes of deep sleep still gives a range one can hit.
        assertEquals(75.0..85.0, story.stages.first { it.stage == SleepStage.DEEP }.range)
        assertEquals("Longer than most of your nights.", story(20, night(TODAY, wake = "08:00", asleep = 520.0)).reason)
    }

    @Test
    fun `short nights say why`() {
        val late = story(20, night(TODAY, bed = "00:30", asleep = 380.0))
        assertEquals("A short night", late.verdict)
        assertEquals("1 h 16 min less than you needed. You went to bed 1 h 30 min later than usual.", late.reason.replace(' ', ' '))
        assertEquals("You went to bed 1 h 30 min later than usual and got up at your usual time.", late.hoursNote?.replace(' ', ' '))

        val early = story(20, night(TODAY, wake = "06:00", asleep = 410.0))
        assertEquals("A little short", early.verdict)
        assertEquals("46 min less than you needed. You got up 1 h earlier than usual.", early.reason.replace(' ', ' '))
    }

    @Test
    fun `both hours moved`() {
        val usual = assertNotNull(UsualHours.of(List(10) { ClockHours(-60.0, 420.0) }))
        fun note(bed: Double, wake: Double) = SleepStory.compare(ClockHours(bed, wake), usual).replace(' ', ' ')
        assertEquals("You went to bed 1 h and got up 45 min later than usual.", note(0.0, 465.0))
        assertEquals("You went to bed 1 h later than usual and got up 45 min earlier than usual.", note(0.0, 375.0))
        assertEquals("You went to bed at your usual time and got up 45 min later than usual.", note(-60.0, 465.0))
        assertEquals("Both inside your usual hours.", note(-52.0, 428.0))
    }

    @Test
    fun `a band that only knew asleep`() {
        val story = story(20, night(TODAY, isStaged = false))
        assertTrue(story.stages.isEmpty())
        assertEquals(
            "The night, from 23:00 to 07:00. Your band recorded that you were asleep, not how deeply.",
            nightWords(night(TODAY, isStaged = false)),
        )
    }

    @Test
    fun `naps are listed in order and count`() {
        val naps = listOf("15:00" to "15:40", "11:00" to "11:20").mapIndexed { i, (from, to) ->
            val base = night(TODAY, bed = "00:00", wake = to, isStaged = false)
            base.copy(id = "nap$i", start = night(TODAY, bed = "00:00", wake = from).end, minutesAsleep = 20.0, isMainSleep = false)
        }
        val story = story(3, night(TODAY), *naps.toTypedArray())
        assertEquals(listOf("nap1", "nap0"), story.naps.map { it.id })
        assertEquals(500.0, story.slept)
    }

    @Test
    fun `gaps stay gaps`() {
        val all = days(20) { ago, day -> day.takeIf { ago != 3 } }
        val nights = SleepStory(TODAY, all[TODAY], all.before(), isToday = true).nights
        assertNull(nights.first { it.first == daysAgo(3) }.second)
        assertEquals(13, nights.count { it.second != null })
    }

    @Test
    fun `the night the clocks change`() {
        val session = night("2026-10-25")
        assertEquals(9 * 60.0, session.minutesInBed)
        assertTrue(nightWords(session).startsWith("The night, from 23:00 to 07:00."))
        assertEquals("07:00", nightReading(session, 1f).day)
    }

    @Test
    fun `reading under the finger`() {
        val session = night(TODAY)
        assertEquals(ChartReading("23:00", "Deep"), nightReading(session, 0f))
        // Nothing recorded for the last minutes.
        assertEquals(ChartReading("07:00", "Asleep"), nightReading(session, 1.2f))
        phone.use(Locale.US, is24Hour = false)
        assertEquals("11:00 PM", nightReading(session, -1f).day)
    }
}
