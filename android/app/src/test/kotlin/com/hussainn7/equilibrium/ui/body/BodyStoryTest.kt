package com.hussainn7.equilibrium.ui.body

import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.model.JournalEntry
import com.hussainn7.equilibrium.core.model.JournalFactor
import com.hussainn7.equilibrium.core.model.Workout
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.charts.ClockHours
import com.hussainn7.equilibrium.ui.days
import com.hussainn7.equilibrium.ui.daysAgo
import com.hussainn7.equilibrium.ui.shell.PhoneSettings
import com.hussainn7.equilibrium.ui.trends.TrendDay
import com.hussainn7.equilibrium.ui.trends.TrendHistory
import com.hussainn7.equilibrium.ui.trends.history
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BodyStoryTest {
    @get:Rule val phone = PhoneSettings()

    private val isWeekend = { day: LocalDate -> day.dayOfWeek >= DayOfWeek.SATURDAY }

    private fun story(history: TrendHistory, journal: List<JournalEntry> = emptyList(), summaries: Map<String, DaySummary> = emptyMap()) =
        BodyStory(history, summaries, journal.associateBy { it.date }, isWeekend)

    /** Four months in which something changed 60 days ago. */
    private fun months(then: (TrendDay) -> TrendDay, now: (TrendDay) -> TrendDay) =
        story(history(130) { ago, day -> if (ago > 60) then(day) else now(day) })

    @Test
    fun `nothing, then the first weeks`() {
        val empty = story(TrendHistory(TODAY, listOf(TrendDay(TODAY))))
        assertEquals("Nothing here yet", empty.lead.headline)
        assertTrue(empty.rows.isEmpty())
        assertNull(empty.hours)

        val early = story(history(20) { _, day -> day.copy(restingHR = 52.0) })
        assertEquals("Your first weeks", early.lead.headline)
        assertEquals(listOf(BodyStory.Row(BodyValue.RESTING_HR, 52.0, null)), early.rows)
        assertEquals(1 to 30, early.span to early.points.size)
        assertNull(early.thenName)
    }

    @Test
    fun `the biggest change leads`() {
        val story = months({ it.copy(restingHR = 58.0, hrv = 60.0) }, { it.copy(restingHR = 52.0, hrv = 66.0) })
        assertEquals("Your resting heart rate is lower than in September", story.lead.headline)
        assertEquals("58 bpm then and 52 bpm now. Your HRV is higher, 60 ms then and 66 ms now.", story.lead.detail)
        assertEquals(BodyValue.RESTING_HR, story.lead.leading)
        assertEquals("September", story.thenName)
    }

    @Test
    fun `distance follows steps`() {
        val story = months({ it.copy(steps = 6000.0, meters = 4000.0) }, { it.copy(steps = 9000.0, meters = 6100.0) })
        assertEquals("You walk more than in September", story.lead.headline)
        assertEquals("On average 2.5 mi then and 3.8 mi now.", story.lead.detail)
    }

    @Test
    fun `nothing moved`() {
        val story = months({ it.copy(restingHR = 52.0) }, { it.copy(restingHR = 53.0) })
        assertEquals("Much the same as in September", story.lead.headline)
        assertNull(story.lead.leading)
    }

    @Test
    fun `today's steps don't count yet`() {
        val story = story(history(10) { ago, day -> day.copy(steps = if (ago == 0) 10.0 else 8000.0) })
        assertEquals(8000.0, story.rows.single().now)
    }

    // Values

    @Test
    fun `numbers of the region`() {
        assertEquals("8,120", BodyValue.STEPS.text(8123.0))
        assertEquals("44.0", BodyValue.VO2_MAX.text(44.0))
        assertEquals("44", BodyValue.VO2_MAX.axis(44.0))
        assertEquals("3.1 mi", BodyValue.DISTANCE.text(length(5000.0)))
        phone.use(Locale.GERMANY)
        assertEquals("8.120", BodyValue.STEPS.text(8123.0))
        assertEquals("5,0 km", BodyValue.DISTANCE.text(length(5000.0)))
    }

    @Test
    fun `miles where roads are in miles`() {
        assertTrue(usesMiles(Locale.US))
        assertTrue(usesMiles(Locale.UK))
        assertEquals(false, usesMiles(Locale.forLanguageTag("en-DE")))
        assertEquals(false, usesMiles(Locale.forLanguageTag("en-US-u-ms-metric")))
        assertTrue(usesMiles(Locale.forLanguageTag("de-DE-u-ms-ussystem")))
    }

    // Hours of the week

    private fun week(count: Int, weekend: ClockHours) = WeekHours.of(
        history(count) { _, day -> day.copy(hours = if (isWeekend(LocalDate.parse(day.day))) weekend else ClockHours(-60.0, 420.0)) }.days, isWeekend,
    )

    @Test
    fun `weekends next to weekdays`() {
        fun sentence(bed: Double, wake: Double) = assertNotNull(week(28, ClockHours(bed, wake))).sentence.replace(' ', ' ')
        assertEquals("You keep much the same hours all week.", sentence(-50.0, 430.0))
        assertEquals("At weekends you go to bed 1 h later and get up at the same time.", sentence(0.0, 420.0))
        assertEquals("At weekends you get up 1 h 30 min later.", sentence(-60.0, 510.0))
        assertEquals("At weekends you go to bed 30 min earlier and get up 1 h later.", sentence(-90.0, 480.0))
    }

    @Test
    fun `too few nights of a kind`() {
        assertNull(week(6, ClockHours(0.0, 480.0)))
        assertNull(week(12, ClockHours(0.0, 480.0))?.weekends?.usual)
    }

    // Workouts and notes

    private fun workout(minutes: Long, meters: Double? = null): Workout {
        val start = Instant.parse("2026-12-20T09:00:00Z")
        return Workout("run", "Run", start, start.plusSeconds(minutes * 60), distanceMeters = meters)
    }

    @Test
    fun `workouts of three months`() {
        val summaries = days(100) { ago, day -> if (ago in listOf(2, 40, 95)) day.copy(workouts = listOf(workout(42))) else day }
        val story = story(TrendHistory.of(summaries, TODAY), summaries = summaries)
        assertEquals(listOf(daysAgo(2), daysAgo(40)).toSet(), story.sessions.map { it.day }.toSet())
        assertEquals("One in the last 30 days, about 40 min.", story.recentSessions.replace(' ', ' '))
        assertEquals("None in the last 30 days.", BodyStory.summary(emptyList(), daysAgo(29)))
    }

    @Test
    fun `a workout in one line`() {
        fun words(meters: Double?) = sessionWords(BodyStory.Session(daysAgo(4), workout(42, meters)), TODAY).replace(' ', ' ')
        assertEquals("Sun 20 Dec · 42 min · 4.8 mi", words(7800.0))
        assertEquals("Sun 20 Dec · 42 min", words(40.0))
        assertEquals("Sun 20 Dec · 42 min", words(null))
    }

    @Test
    fun `notes that say something`() {
        val notes = listOf(
            JournalEntry(daysAgo(3), setOf(JournalFactor.LATE_MEAL, JournalFactor.ALCOHOL), "Dinner with friends"),
            JournalEntry(daysAgo(1)), JournalEntry(daysAgo(2), note = "long walk"),
        )
        assertEquals(listOf("Long walk", "Alcohol, late meal, Dinner with friends"), story(history(5) { _, day -> day }, notes).notes.map(::noteWords))
    }
}
