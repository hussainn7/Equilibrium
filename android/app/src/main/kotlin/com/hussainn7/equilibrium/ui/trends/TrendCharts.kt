package com.hussainn7.equilibrium.ui.trends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.charts.BedWakeChart
import com.hussainn7.equilibrium.ui.charts.ChartScale
import com.hussainn7.equilibrium.ui.charts.ChartSelection
import com.hussainn7.equilibrium.ui.charts.ChartTitle
import com.hussainn7.equilibrium.ui.charts.ClockHours
import com.hussainn7.equilibrium.ui.charts.LoadRangeChart
import com.hussainn7.equilibrium.ui.charts.Prose
import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.charts.TrendChart
import com.hussainn7.equilibrium.ui.charts.TrendStyle
import com.hussainn7.equilibrium.ui.charts.rememberChartSelection
import com.hussainn7.equilibrium.ui.design.ChartKey
import com.hussainn7.equilibrium.ui.design.KeyMark
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.today.night.MissingWords

/** The charts of one view of Trends. They share the day under the finger. */
@Composable
fun TrendCharts(page: TrendPage, modifier: Modifier = Modifier) {
    val selection = rememberChartSelection()
    Column(modifier, Arrangement.spacedBy(34.dp)) {
        when (page.metric) {
            TrendMetric.BALANCE -> {
                Ranges(page, selection)
                if (page.has(TrendMeasure.RECOVERY)) MeasureChart(TrendMeasure.RECOVERY, page, selection)
            }
            TrendMetric.RECOVERY, TrendMetric.LOAD -> MeasureChart(page.metric.measure, page, selection, isMain = true)
            TrendMetric.SLEEP -> {
                MeasureChart(TrendMeasure.SLEEP, page, selection, isMain = true)
                if (page.nights.any { it.second != null }) Hours(page, selection)
            }
            TrendMetric.HEART_RATE -> {
                MeasureChart(TrendMeasure.RESTING_HR, page, selection, isMain = true)
                if (page.has(TrendMeasure.HRV)) {
                    MeasureChart(TrendMeasure.HRV, page, selection)
                } else {
                    Prose(MissingWords.TREND_WITHOUT_HRV)
                }
            }
        }
        if (page.comparison != null) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                MeasureChart(page.comparison, page, selection)
                if (page.link != null) Text(page.link, Role.REASON)
            }
        }
    }
}

@Composable
private fun Ranges(page: TrendPage, selection: ChartSelection) {
    val isYear = page.period == TrendPeriod.YEAR
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ChartTitle(
            if (isYear) "Load against your range" else "Load against that day’s range",
            idle = if (isYear) TrendPage.WEEKLY else "", role = Role.ROW,
        ) { page.reading(selection.day) { page.text(TrendMeasure.LOAD, it) } }
        LoadRangeChart(page.loads, selection, typical = page.typicalLoad, span = page.span, showsNumbers = page.showsScores)
        ChartKey(
            *listOfNotNull(
                KeyMark.BUBBLE to "Load",
                (KeyMark.RANGE to "Range").takeIf { page.loads.any { it.range != null } },
                page.typicalLoad?.let {
                    KeyMark.TYPICAL_LINE to if (page.showsScores) "Typical day, ${Say.whole(it)}" else "Typical day"
                },
            ).toTypedArray(),
        )
    }
}

@Composable
private fun Hours(page: TrendPage, selection: ChartSelection) {
    fun words(hours: ClockHours) = "${ClockHours.time(hours.bed)} – ${ClockHours.time(hours.wake)}"
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ChartTitle(
            "Bed and wake", idle = if (page.period == TrendPeriod.YEAR) TrendPage.WEEKLY else "",
            widest = words(ClockHours(-60.0, 620.0)), role = Role.ROW,
        ) { page.reading(selection.day) { day -> day.hours?.let(::words) } }
        BedWakeChart(page.nights, page.usualHours, selection, span = page.span)
        if (page.usualHours != null) ChartKey(KeyMark.BAND to "Your usual hours")
        if (page.regularity != null) Prose(page.regularity)
    }
}

/**
 * One value over time, under its name.
 *
 * @param isMain the first chart explains its signs.
 */
@Composable
private fun MeasureChart(measure: TrendMeasure, page: TrendPage, selection: ChartSelection, isMain: Boolean = false) {
    val isAmount = measure == TrendMeasure.SLEEP || measure == TrendMeasure.LOAD
    val usual = page.usual[measure]?.range
    val points = remember(page, measure) { page.points.map { it.day to measure.value(it) } }
    val format = remember(page, measure) { { value: Double -> page.axis(measure, value) } }
    val scale = remember(page, measure) {
        when {
            measure == TrendMeasure.SLEEP -> ChartScale.hours(points.mapNotNull { it.second })
            // Words only make sense against the whole scale.
            measure.isScore && !page.showsScores -> ChartScale.covering(0.0..100.0, step = 50.0)
            else -> null
        }
    }
    val title = measure.title
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ChartTitle(
            title, idle = page.idle(measure), role = Role.ROW,
            widest = if (measure == TrendMeasure.SLEEP) "10 h 00" else if (measure.isScore) "100" else "100 bpm",
        ) { page.reading(selection.day) { page.text(measure, it) } }
        TrendChart(
            points, title, selection, usual = usual, scale = scale, span = page.span, format = format,
            exact = if (measure == TrendMeasure.SLEEP) remember(measure) { measure::text } else format,
            style = if (isAmount) TrendStyle.AMOUNTS else TrendStyle.LINE,
            showsValues = isMain && measure != TrendMeasure.SLEEP && (page.showsScores || !measure.isScore),
            height = if (isMain) 152f else 112f,
        )
        val lastWord = if (page.span > 1) "This week" else if (measure == TrendMeasure.SLEEP) "Last night" else "Today"
        val key = listOfNotNull(
            (if (isAmount) KeyMark.AMOUNT else KeyMark.LINE).to(measure.label).takeIf { isMain },
            (KeyMark.BUBBLE to lastWord).takeIf { isMain && points.last().second != null },
            (KeyMark.BAND to "Your usual").takeIf { usual != null },
        )
        if (key.isNotEmpty()) ChartKey(*key.toTypedArray())
    }
}

private val TrendMeasure.title: String
    get() = when (this) {
        TrendMeasure.RECOVERY -> "Recovery each morning"
        TrendMeasure.LOAD -> "Load each day"
        TrendMeasure.SLEEP -> "Time asleep"
        TrendMeasure.RESTING_HR, TrendMeasure.HRV -> label
    }
