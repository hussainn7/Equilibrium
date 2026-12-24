package com.hussainn7.equilibrium.ui.charts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.hussainn7.equilibrium.ui.shell.LocalApp
import kotlin.math.max

/**
 * Bed to wake for each night, over the hours you usually go to bed and get up.
 *
 * @param nights oldest first, one entry per day; null leaves a gap.
 * @param span 7 when each line is the average of a week.
 */
@Composable
fun BedWakeChart(
    nights: List<Pair<String, ClockHours?>>, usual: UsualHours?, selection: ChartSelection, modifier: Modifier = Modifier, span: Int = 1,
) {
    val today = LocalApp.current.today
    val axis = remember(nights, today, span) { ChartDays(nights.map { it.first }, today, span, todayWord = "Last night") }
    val scale = remember(nights, usual) { clockScale(nights.mapNotNull { it.second }, usual) }
    val labels = remember(scale) { scale.ticks.map(ClockHours::axis) }
    val spoken = remember(nights, usual, span) { "Bed and wake times. " + bedWakeWords(nights.map { it.second }, usual, span) }

    DayChart(axis, labels, selection, spoken, 168f, modifier) { growth ->
        // Evening at the top, morning at the bottom.
        fun y(minutes: Double) = frame.y(1 - scale.position(minutes))
        if (usual != null) for (range in listOf(usual.bed, usual.wake)) band(y(range.start), y(range.endInclusive))
        scale.ticks.forEachIndexed { i, tick -> value(labels[i], y(tick)) }
        axis.draw(this)

        val width = (frame.column * 0.24f).coerceIn(2f, 5f)
        val cap = minOf(12f, frame.column * 0.66f)
        nights.forEachIndexed { i, (_, night) ->
            if (night == null) return@forEachIndexed
            val isLast = i == nights.lastIndex
            val bed = y(night.bed)
            val wake = bed + (y(night.wake) - bed) * growth
            post(frame.x(i), bed, wake, if (isLast) minOf(7f, width * 1.7f) else width, if (isLast) palette.steel else palette.steel2)
            for (end in listOf(bed, wake)) cap(frame.x(i), end, cap)
        }
        val selected = nights.indexOfFirst { it.first == selection.day }
        if (selected >= 0) hairline(frame.x(selected))
    }
}

/** Some air around the earliest bed and the latest wake time. */
internal fun clockScale(nights: List<ClockHours>, usual: UsualHours?): ChartScale {
    val bed = (nights.map { it.bed } + listOfNotNull(usual?.bed?.start)).minOrNull() ?: -60.0
    val wake = (nights.map { it.wake } + listOfNotNull(usual?.wake?.endInclusive)).maxOrNull() ?: 420.0
    val span = max(wake - bed, 60.0)
    return ChartScale.covering(bed - 20..bed + span + 20, step = if (span > 960) 240.0 else 120.0)
}

private fun bedWakeWords(nights: List<ClockHours?>, usual: UsualHours?, span: Int): String {
    if (span > 1) {
        val known = UsualHours.of(nights.filterNotNull()) ?: return "Not enough weeks yet."
        return "On average to bed at ${ClockHours.time(known.averageBed)} and up at ${ClockHours.time(known.averageWake)}."
    }
    val last = nights.lastOrNull() ?: return "No sleep recorded last night."
    val words = "Last night ${ClockHours.time(last.bed)} to ${ClockHours.time(last.wake)}."
    if (usual == null) return words
    return "$words Usually to bed around ${ClockHours.time(usual.averageBed)} and up around ${ClockHours.time(usual.averageWake)}."
}
