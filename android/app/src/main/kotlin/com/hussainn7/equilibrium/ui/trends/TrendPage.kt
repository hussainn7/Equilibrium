package com.hussainn7.equilibrium.ui.trends

import androidx.compose.runtime.Immutable
import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.engine.Zone
import com.hussainn7.equilibrium.ui.charts.ChartDays
import com.hussainn7.equilibrium.ui.charts.ChartReading
import com.hussainn7.equilibrium.ui.charts.ClockHours
import com.hussainn7.equilibrium.ui.charts.LoadDay
import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.charts.Usual
import com.hussainn7.equilibrium.ui.charts.UsualHours
import com.hussainn7.equilibrium.ui.today.night.word

/** One view of Trends, worked out when something changes and not while drawing. */
@Immutable
class TrendPage(
    val metric: TrendMetric, val period: TrendPeriod, comparison: TrendMeasure?, history: TrendHistory, val showsScores: Boolean,
) {
    val story: TrendStory = TrendStories.story(metric, period, history, showsScores)

    /** One per point: a day, or the average of a week when looking at a year. */
    val points: List<TrendDay> = if (period == TrendPeriod.YEAR) history.weeks else history.last(period.length)
    val span: Int = if (period == TrendPeriod.YEAR) 7 else 1
    val typicalLoad: Double? = history.typicalLoad

    // "Usual" is about the last month, so it says nothing about a year of averages.
    val usual: Map<TrendMeasure, Usual?> =
        if (period == TrendPeriod.YEAR) emptyMap() else TrendMeasure.entries.associateWith { history.usual(it.value) }
    val usualHours: UsualHours? = if (period == TrendPeriod.YEAR) null else UsualHours.of(history.before(1, 30).mapNotNull { it.hours })
    val regularity: String? =
        if (metric == TrendMetric.SLEEP) TrendStories.regularity(history.last(period.length).mapNotNull { it.hours }) else null

    /** What can be put next to this. Fewer than three points say nothing next to each other. */
    val comparisons: List<TrendMeasure> = metric.comparisons.filter { measure -> points.count { measure.value(it) != null } >= 3 }
    val comparison: TrendMeasure? = comparison?.takeIf { it in comparisons }

    /** What the comparison shows, in words. */
    val link: String? = this.comparison?.let { TrendStories.link(metric.measure, it, period, history, showsScores) }

    val loads: List<LoadDay> = points.map { LoadDay(it.day, it.load, it.range) }
    val nights: List<Pair<String, ClockHours?>> = points.map { it.day to it.hours }
    private val axis = ChartDays(points.map { it.day }, history.today, span)

    fun has(measure: TrendMeasure): Boolean = points.any { measure.value(it) != null }

    /** Without a single value there are words but no empty axes. */
    val hasChart: Boolean = has(metric.measure) || metric == TrendMetric.HEART_RATE && has(TrendMeasure.HRV)

    /** What stands on the right of a title while no finger is on the chart. */
    fun idle(measure: TrendMeasure): String {
        if (period == TrendPeriod.YEAR) return WEEKLY
        val usual = usual[measure]?.takeIf { showsScores || !measure.isScore } ?: return ""
        return "Usual ${measure.text(usual.average)}"
    }

    fun reading(day: String?, value: (TrendDay) -> String?): ChartReading? {
        val point = day?.let { points.firstOrNull { it.day == day } } ?: return null
        return ChartReading(axis.name(day), value(point) ?: "No data")
    }

    /** A value under the finger. Scores become words for people who hide them. */
    fun text(measure: TrendMeasure, day: TrendDay): String? {
        val value = measure.value(day) ?: return null
        if (!measure.isScore || showsScores) return measure.text(value)
        if (measure == TrendMeasure.RECOVERY) return Zone.of(value).word
        return when (day.state) {
            BalanceState.OVER -> "Over"
            BalanceState.ROOM -> "Under"
            BalanceState.BALANCED -> "In range"
            else -> "No range"
        }
    }

    /** A value on the axis. */
    fun axis(measure: TrendMeasure, value: Double): String = when {
        measure == TrendMeasure.SLEEP -> Say.hourLabel(value)
        showsScores || !measure.isScore -> Say.whole(value)
        measure == TrendMeasure.RECOVERY -> Zone.of(value).word
        else -> if (value == 0.0) "Easy" else if (value == 100.0) "Hard" else ""
    }

    companion object {
        const val WEEKLY = "Weekly averages"
    }
}
