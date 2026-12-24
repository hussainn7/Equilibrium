package com.hussainn7.equilibrium.ui.charts

import com.hussainn7.equilibrium.core.engine.Stats
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.ui.shell.DayLabel
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * When a night began and ended, in minutes on the clock from the midnight before waking up:
 * 23:12 is −48 and 07:04 is 424. Read off the wall clock, so nights stay in line across
 * midnight and when the clocks change.
 */
data class ClockHours(val bed: Double, val wake: Double) {
    companion object {
        fun of(day: String, bed: Instant, wake: Instant, zone: ZoneId = ZoneId.systemDefault()) =
            ClockHours(minutes(bed, day, zone), minutes(wake, day, zone))

        private fun minutes(instant: Instant, day: String, zone: ZoneId): Double {
            val time = instant.atZone(zone)
            val days = DayKey.distance(day, time.toLocalDate().toString()) ?: 0
            return (days * 1440 + time.hour * 60 + time.minute).toDouble()
        }

        /** "23:12" or "11:12 PM", as the phone shows times. */
        fun time(minutes: Double): String = DayLabel.time(clock(minutes))

        /** Shorter, for an axis: "23:00" or "11 PM". */
        fun axis(minutes: Double): String = DayLabel.hour(clock(minutes))

        private fun clock(minutes: Double): LocalTime = LocalTime.ofSecondOfDay(Math.floorMod(minutes.roundToInt(), 1440) * 60L)
    }
}

/** The hours someone usually goes to bed and gets up. */
data class UsualHours(
    val bed: ClosedFloatingPointRange<Double>,
    val wake: ClosedFloatingPointRange<Double>,
    val averageBed: Double,
    val averageWake: Double,
) {
    companion object {
        /** Needs a week of nights. */
        fun of(nights: List<ClockHours>): UsualHours? {
            val bed = Stats.usualRange(nights.map { it.bed }) ?: return null
            val wake = Stats.usualRange(nights.map { it.wake }) ?: return null
            return UsualHours(bed, wake, Stats.mean(nights.map { it.bed }), Stats.mean(nights.map { it.wake }))
        }
    }
}
