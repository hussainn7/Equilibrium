package com.hussainn7.equilibrium.ui.body

import androidx.compose.runtime.Immutable
import com.hussainn7.equilibrium.core.engine.Stats
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.ui.charts.ClockHours
import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.charts.UsualHours
import com.hussainn7.equilibrium.ui.trends.TrendDay
import java.time.LocalDate
import kotlin.math.abs

/**
 * When someone usually sleeps on weekdays and at weekends. A night belongs to the day it
 * ends on, so the night to Saturday is the first of the weekend.
 */
@Immutable
class WeekHours private constructor(val weekdays: Part, val weekends: Part) {
    /** @param usual null below a week of nights. */
    data class Part(val hours: ClockHours, val usual: UsualHours?)

    val sentence: String = run {
        val bed = weekends.hours.bed - weekdays.hours.bed
        val wake = weekends.hours.wake - weekdays.hours.wake
        fun move(minutes: Double) = "${Say.about(abs(minutes))} ${if (minutes > 0) "later" else "earlier"}"
        val bedMoves = abs(bed) >= 20
        val wakeMoves = abs(wake) >= 20
        when {
            bedMoves && wakeMoves -> "At weekends you go to bed ${move(bed)} and get up ${move(wake)}."
            bedMoves -> "At weekends you go to bed ${move(bed)} and get up at the same time."
            wakeMoves -> "At weekends you get up ${move(wake)}."
            else -> "You keep much the same hours all week."
        }
    }

    companion object {
        /** Null while there are too few nights of either kind. */
        fun of(days: List<TrendDay>, isWeekend: (LocalDate) -> Boolean): WeekHours? {
            val (weekend, ordinary) = days.filter { it.hours != null }.partition { day -> DayKey.date(day.day)?.let(isWeekend) == true }
            return WeekHours(part(ordinary, least = 5) ?: return null, part(weekend, least = 3) ?: return null)
        }

        private fun part(days: List<TrendDay>, least: Int): Part? {
            val nights = days.mapNotNull { it.hours }
            if (nights.size < least) return null
            return Part(ClockHours(Stats.mean(nights.map { it.bed }), Stats.mean(nights.map { it.wake })), UsualHours.of(nights))
        }
    }
}
