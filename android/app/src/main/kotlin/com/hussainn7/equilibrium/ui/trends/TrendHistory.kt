package com.hussainn7.equilibrium.ui.trends

import androidx.compose.runtime.Immutable
import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.Stats
import com.hussainn7.equilibrium.core.engine.Vital
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.HRVKind
import com.hussainn7.equilibrium.core.model.rounded
import com.hussainn7.equilibrium.ui.charts.ClockHours
import com.hussainn7.equilibrium.ui.charts.Usual
import com.hussainn7.equilibrium.ui.charts.clockHours
import com.hussainn7.equilibrium.ui.charts.measuredLoad
import com.hussainn7.equilibrium.ui.charts.range
import com.hussainn7.equilibrium.ui.charts.settledRecovery
import com.hussainn7.equilibrium.ui.charts.slept

/**
 * One day, or the average of one week, reduced to what trends are made of.
 *
 * @param day for a week, its first day.
 * @param range the load that suited the day.
 */
@Immutable
data class TrendDay(
    val day: String,
    val recovery: Double? = null,
    val load: Double? = null,
    val range: ClosedFloatingPointRange<Double>? = null,
    val slept: Double? = null,
    val need: Double? = null,
    val hours: ClockHours? = null,
    val hrv: Double? = null,
    val restingHR: Double? = null,
    val steps: Double? = null,
    val meters: Double? = null,
    val vo2Max: Double? = null,
) {
    /** The load against its range, compared as both are shown. Null when either is missing. */
    val state: BalanceState?
        get() = when {
            load == null || range == null -> null
            load.rounded() > range.endInclusive.rounded() -> BalanceState.OVER
            load.rounded() < range.start.rounded() -> BalanceState.ROOM
            else -> BalanceState.BALANCED
        }
    val isOver: Boolean get() = state == BalanceState.OVER

    companion object {
        /** Two ways of measuring HRV give different numbers, so only [hrvKind] counts. */
        fun of(summary: DaySummary, hrvKind: HRVKind?) = TrendDay(
            day = summary.date,
            recovery = summary.settledRecovery,
            load = summary.measuredLoad,
            range = summary.range,
            slept = summary.slept,
            need = summary.slept?.let { summary.sleep?.needMinutes },
            hours = summary.clockHours,
            hrv = summary.record.hrv.takeIf { summary.record.hrvKind == hrvKind },
            restingHR = summary.record.restingHR,
            steps = summary.record.steps?.toDouble(),
            meters = summary.record.distanceMeters,
            vo2Max = summary.record.vo2Max,
        )

        /** A week needs three values to stand for itself. */
        fun average(week: List<TrendDay>): TrendDay {
            fun mean(value: (TrendDay) -> Double?) = week.mapNotNull(value).takeIf { it.size >= 3 }?.let(Stats::mean)
            val low = mean { it.range?.start }
            val high = mean { it.range?.endInclusive }
            val bed = mean { it.hours?.bed }
            val wake = mean { it.hours?.wake }
            return TrendDay(
                day = week.first().day,
                recovery = mean { it.recovery },
                load = mean { it.load },
                range = if (low != null && high != null) low..high else null,
                slept = mean { it.slept },
                need = mean { it.need },
                hours = if (bed != null && wake != null) ClockHours(bed, wake) else null,
                hrv = mean { it.hrv },
                restingHR = mean { it.restingHR },
                steps = mean { it.steps },
                meters = mean { it.meters },
                // Fitness only gets a new value now and then.
                vo2Max = week.mapNotNull { it.vo2Max }.takeIf { it.isNotEmpty() }?.let(Stats::mean),
            )
        }
    }
}

/**
 * Up to a year of days without holes in the calendar.
 *
 * @param days oldest first, ending [today].
 * @param typicalLoad the load of an ordinary day.
 */
@Immutable
class TrendHistory(
    val today: String,
    val days: List<TrendDay>,
    val typicalLoad: Double? = null,
    private val usualVitals: Map<TrendMeasure, Usual?> = emptyMap(),
) {
    /** Exactly [count] days ending today. Days before the first one are empty. */
    fun last(count: Int): List<TrendDay> {
        if (days.size >= count) return days.takeLast(count)
        return DayKey.last(count, today).take(count - days.size).map { TrendDay(it) } + days
    }

    /** The [count] days before the last [skipped]. */
    fun before(skipped: Int, count: Int): List<TrendDay> = days.dropLast(skipped).takeLast(count)

    /** Your usual for a value: the 30 days before today. */
    fun usual(measure: TrendMeasure): Usual? = when (measure) {
        TrendMeasure.HRV, TrendMeasure.RESTING_HR -> usualVitals[measure]
        else -> Usual.of(before(1, 30).mapNotNull(measure.value))
    }

    /**
     * Averages of seven days each, the last one ending today. At least a quarter of a year,
     * at most all of it, and no empty stretch before the first data beyond that.
     */
    val weeks: List<TrendDay> = run {
        val all = last(((days.size + 6) / 7).coerceIn(13, 52) * 7)
        // Today isn't finished, so it would pull this week down.
        val today = all.last().run { copy(load = load.takeIf { isOver }, steps = null, meters = null) }
        (all.dropLast(1) + today).chunked(7, TrendDay::average)
    }

    companion object {
        fun of(summaries: Map<String, DaySummary>, today: String): TrendHistory {
            val kind = summaries.values.filter { it.record.hrv != null }.maxByOrNull { it.date }?.record?.hrvKind
            val first = summaries.keys.filter { it <= today }.minOrNull() ?: today
            val days = DayKey.keys(maxOf(first, DayKey.addDays(today, -363)), today).map { key ->
                summaries[key]?.let { TrendDay.of(it, kind) } ?: TrendDay(key)
            }
            // From the last night that has one, because today may not be measured yet.
            val week = DayKey.last(7, today).reversed().mapNotNull { summaries[it] }
            fun usual(vital: Vital) = week.firstNotNullOfOrNull { day -> day.vital(vital)?.let(Usual::of) }
            val vitals = mapOf(TrendMeasure.HRV to usual(Vital.HRV), TrendMeasure.RESTING_HR to usual(Vital.RESTING_HR))
            return TrendHistory(today, days, summaries[today]?.balance?.typicalLoad, vitals)
        }
    }
}
