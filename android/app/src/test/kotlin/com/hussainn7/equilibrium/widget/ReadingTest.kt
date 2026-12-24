package com.hussainn7.equilibrium.widget

import com.hussainn7.equilibrium.core.data.Snapshot
import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.model.Night
import com.hussainn7.equilibrium.ui.design.VialReading
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReadingTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val clock = clock(berlin, "HH:mm")

    private fun clock(zone: ZoneId, time: String) = listOf(time, "EEE $time", "d MMM", "EEE")
        .map { DateTimeFormatter.ofPattern(it, Locale.ENGLISH) }
        .let { (time, weekdayAndTime, date, weekday) -> Clock(zone, time, weekdayAndTime, date, weekday) }

    private fun at(text: String, zone: ZoneId = berlin): Instant = LocalDateTime.parse(text).atZone(zone).toInstant()

    /** Thursday morning after a good night. */
    private val morning = Snapshot(
        date = "2026-12-24", updatedAt = at("2026-12-24T07:10"), recovery = 78, load = 12.0,
        targetLow = 40.2, targetHigh = 58.2, typicalLoad = 36.0, state = BalanceState.ROOM,
        sleptMinutes = 460.0, needMinutes = 456.0, headline = "Room to push",
        night = Night(at("2026-12-23T23:12"), at("2026-12-24T07:04"), "lldr"), nextNeedMinutes = 483.0,
        week = listOf(
            Snapshot.Point("2026-12-22", load = 60.0, low = 30.0, high = 48.0, state = BalanceState.OVER),
            Snapshot.Point("2026-12-23"),
            Snapshot.Point("2026-12-24", load = 12.0, low = 40.2, high = 58.2, state = BalanceState.ROOM),
        ),
        isDemo = false,
    )

    private fun reading(snapshot: Snapshot?, now: String) = Reading(snapshot, at(now), clock)

    @Test
    fun aFreshMorning() {
        val reading = reading(morning, "2026-12-24T09:00")
        assertEquals("Room to push", reading.headline)
        assertEquals("07:10", reading.time)
        assertEquals("40–58", reading.range)
        assertEquals(VialReading.State.KNOWN, reading.vial.state)
        assertEquals(listOf("78", "12"), listOf(reading.recovery, reading.load))
        assertEquals("All you needed", reading.sleepVerdict)
        assertEquals("23:12" to "07:04", reading.bedAndWake)
        assertEquals("Aim for 8 h 5 min of sleep tonight", reading.footer)
        assertFalse(reading.isStale)
        assertEquals(
            "Balance. Room to push. Load 12 so far. Today’s range 40 to 58. A typical day is 36. Data from 07:10.",
            reading.spokenBalance,
        )
        assertEquals("Sleep. 7 h 40 min. All you needed. From 23:12 to 07:04.", reading.spokenSleep)
    }

    @Test
    fun sixHoursLaterItSaysHowOldItIs() {
        assertFalse(reading(morning, "2026-12-24T13:10").isStale)
        val reading = reading(morning, "2026-12-24T13:11")
        assertTrue(reading.isStale)
        assertEquals("as of 07:10", reading.time)
        assertEquals("Room to push", reading.headline)
        assertTrue(reading.spokenBalance.endsWith("Data from 07:10."))
    }

    @Test
    fun anEarlierDayKeepsNeitherVerdictNorRange() {
        val reading = reading(morning, "2026-12-25T00:00")
        assertEquals("Waiting for last night", reading.headline)
        assertEquals("Waiting for last night", reading.sleepVerdict)
        assertEquals("Thu 07:10", reading.time)
        assertEquals("", reading.range)
        assertEquals(VialReading.Empty, reading.vial)
        assertEquals(listOf(Reading.NOTHING, Reading.NOTHING), listOf(reading.recovery, reading.load))
        assertNull(reading.slept)
        assertNull(reading.night)
        assertEquals("Balance. Waiting for last night. Data from Thu 07:10.", reading.spokenBalance)
        // The week stays, but nothing in it is today any more.
        assertEquals(listOf("Tue", "Wed", "Thu"), reading.week.map { it.name })
        assertTrue(reading.week.none { it.isToday })
        assertEquals("Under", reading.week.last().word)
        assertEquals("Dotted line: a typical day", reading.footer)
    }

    @Test
    fun aWeekdayIsNotEnoughForOldData() {
        assertEquals("24 Dec", reading(morning, "2027-01-03T10:00").time)
        // Read this morning, but the newest day in it is yesterday.
        val synced = morning.copy(updatedAt = at("2026-12-25T07:30"))
        assertEquals("07:30", reading(synced, "2026-12-25T08:00").time)
        assertEquals("Waiting for last night", reading(synced, "2026-12-25T08:00").headline)
    }

    @Test
    fun learningCountsTheNights() {
        val reading = reading(morning.copy(headline = "Learning your usual", learningNight = 3), "2026-12-24T09:00")
        assertEquals("Learning your usual", reading.headline)
        assertEquals("Night 3 of 5", reading.range)
        assertEquals(VialReading.State.LEARNING, reading.vial.state)
    }

    @Test
    fun aMissingNightIsAwaitedUntilNoon() {
        val snapshot = morning.copy(
            recovery = null, state = BalanceState.UNKNOWN, sleptMinutes = null, needMinutes = null, night = null,
            headline = "Waiting for last night",
        )
        val early = reading(snapshot, "2026-12-24T11:59")
        assertEquals("Waiting for last night", early.headline)
        assertEquals("Waiting for last night", early.sleepVerdict)
        assertEquals("No range", early.range)
        assertEquals(VialReading.State.UNKNOWN, early.vial.state)
        assertEquals(Reading.NOTHING, early.recovery)
        assertEquals("12", early.load)
        assertEquals("No sleep recorded", reading(snapshot, "2026-12-24T12:00").headline)
        assertEquals("No sleep recorded", reading(snapshot, "2026-12-24T12:00").sleepVerdict)

        val withoutRecovery = snapshot.copy(headline = "Sleep is in", sleptMinutes = 400.0, needMinutes = 456.0)
        assertEquals("Sleep is in", reading(withoutRecovery, "2026-12-24T12:00").headline)
        assertEquals("A little short", reading(withoutRecovery, "2026-12-24T12:00").sleepVerdict)
    }

    @Test
    fun neverConnected() {
        val reading = reading(null, "2026-12-24T09:00")
        assertEquals("Open to connect", reading.headline)
        assertEquals("Open to connect", reading.sleepVerdict)
        assertEquals("", reading.time)
        assertEquals("Balance. Open to connect.", reading.spokenBalance)
        assertTrue(reading.week.isEmpty())
        assertFalse(reading.isConnected)
        assertNull(reading.nextChange)
    }

    @Test
    fun wordsInsteadOfScores() {
        val reading = reading(morning.copy(hidesScores = true), "2026-12-24T09:00")
        assertEquals(listOf("High", "Light", "Light load"), listOf(reading.recovery, reading.load, reading.range))
        assertEquals("Balance. Room to push. Load is below today’s range. Data from 07:10.", reading.spokenBalance)
        val shown = with(reading) { listOf(headline, range, recovery, load, spokenBalance, spokenRecovery, spokenLoad, spokenWeek) }
        assertTrue(shown.none { "40" in it || "58" in it || "78" in it })

        val over = morning.copy(hidesScores = true, recovery = 40, load = 70.0, state = BalanceState.OVER)
        assertEquals(listOf("Low", "Hard"), reading(over, "2026-12-24T21:00").let { listOf(it.recovery, it.load) })
    }

    @Test
    fun theDemoNeverGetsOld() {
        val reading = reading(morning.copy(isDemo = true), "2026-12-27T09:00")
        assertEquals("Room to push", reading.headline)
        assertEquals("Demo", reading.time)
        assertFalse(reading.isStale)
        assertTrue(reading.week.last().isToday)
        assertNull(reading.nextChange)
    }

    @Test
    fun timesFollowThePhone() {
        val zone = ZoneId.of("America/New_York")
        val reading = Reading(morning, at("2026-12-24T15:00"), clock(zone, "h:mm a"))
        assertEquals("as of 1:10 AM", reading.time)
        assertEquals("5:12 PM" to "1:04 AM", reading.bedAndWake)
        // Further west it is still the day before. The snapshot is not old because of that.
        val west = Reading(morning, at("2026-12-24T08:00"), clock(ZoneId.of("America/Los_Angeles"), "HH:mm"))
        assertEquals("Room to push", west.headline)
    }

    @Test
    fun daysOfTheWeek() {
        val week = reading(morning, "2026-12-24T09:00").week
        assertEquals(listOf("Over", Reading.NOTHING, "So far"), week.map { it.word })
        assertEquals(listOf(false, false, true), week.map { it.isToday })
        assertEquals(VialReading.State.UNKNOWN, week[1].vial.state)
    }

    @Test
    fun theNextChange() {
        fun next(now: String, snapshot: Snapshot = morning) = reading(snapshot, now).nextChange
        assertEquals(at("2026-12-24T12:00"), next("2026-12-24T09:00"))
        assertEquals(at("2026-12-24T13:11"), next("2026-12-24T12:00"))
        assertEquals(at("2026-12-25T00:00"), next("2026-12-24T13:11"))
        assertEquals(at("2026-12-25T12:00"), next("2026-12-25T00:00"))
        // Midnight on the day the clocks change comes an hour later than on others.
        val spring = morning.copy(date = "2026-03-29", updatedAt = at("2026-03-29T01:30"))
        assertEquals(at("2026-03-30T00:00"), next("2026-03-29T12:30", spring))
    }
}
