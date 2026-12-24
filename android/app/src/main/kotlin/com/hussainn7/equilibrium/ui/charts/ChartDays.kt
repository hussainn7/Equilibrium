package com.hussainn7.equilibrium.ui.charts

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.ui.shell.DayLabel

/**
 * The days along the bottom of a chart.
 *
 * @param span 7 when each point is a week.
 * @param todayWord what the last label says when it is today.
 */
@Immutable
data class ChartDays(val days: List<String>, val today: String, val span: Int = 1, val todayWord: String = "Today") {
    val count: Int get() = days.size
    private val isWeek: Boolean get() = count <= 8 && span == 1

    /** "Tue 15 Dec", or "3–9 Nov" for a week. */
    fun name(day: String): String = if (span > 1) DayLabel.span(day, DayKey.addDays(day, span - 1)) else DayLabel.short(day, today)

    private val weekdays: List<String> by lazy { if (isWeek) days.map(DayLabel::weekday) else emptyList() }
    private val labels: List<AxisLabel> by lazy { if (span > 1) monthLabels(days) { DayLabel.format(it, "LLL") } else dateLabels() }

    private fun dateLabels(): List<AxisLabel> = endLabels(days) { if (it == today) todayWord else DayLabel.date(it) }

    fun draw(pen: ChartPen) {
        if (days.isEmpty()) return
        if (isWeek) drawWeek(pen) else drawLong(pen)
    }

    private fun drawWeek(pen: ChartPen) = with(pen) {
        val fits = weekdays.all { letters.width(it, weight = 650) < frame.column - 3 }
        for ((i, day) in days.withIndex()) {
            val isToday = day == today
            val x = frame.x(i)
            if (isToday) {
                val pointer = Path().apply {
                    moveTo(x, frame.bottom + 2)
                    lineTo(x + 4.5f, frame.bottom + 9)
                    lineTo(x - 4.5f, frame.bottom + 9)
                    close()
                }
                scope.drawPath(pointer, palette.steel)
            }
            text(
                if (fits) weekdays[i] else weekdays[i].take(1), Offset(x, frame.bottom + 11), Offset(0.5f, 0f),
                if (isToday) palette.ink else palette.ink2, weight = if (isToday) 650 else 500,
            )
        }
    }

    private fun drawLong(pen: ChartPen) = with(pen) {
        for (i in days.indices) {
            val isStrong = if (span > 1) labels.any { it.index == i } else (count - 1 - i) % 7 == 0
            bar(frame.x(i) - 0.5f, frame.bottom, 1f, if (isStrong) 8f else 4f, palette.tick)
        }
        for ((label, left) in placed(labels, frame, isCentred = span == 1) { letters.width(it) }) {
            text(label.text, Offset(left, frame.bottom + 11))
        }
    }

    companion object {
        fun height(text: Float): Float = 11 + text * 1.25f
    }
}

/** @param rank 0 matters most; the others give way. */
internal data class AxisLabel(val index: Int, val text: String, val rank: Int)

/** The last day, the first one, and one in the middle. */
internal fun endLabels(days: List<String>, name: (String) -> String): List<AxisLabel> {
    val end = days.lastIndex
    return listOf(end, 0, end / 2).distinct().mapIndexed { rank, i -> AxisLabel(i, name(days[i]), rank) }
}

/** One label where each month begins, newest first so that the latest always has room. */
internal fun monthLabels(days: List<String>, name: (String) -> String): List<AxisLabel> =
    (1..days.lastIndex).filter { days[it].take(7) != days[it - 1].take(7) }.map { AxisLabel(it, name(days[it]), days.size - it) }

/** Labels with their left edge. Those that would touch a more important one are left out. */
internal fun placed(labels: List<AxisLabel>, frame: ChartFrame, isCentred: Boolean, width: (String) -> Float): List<Pair<AxisLabel, Float>> {
    val placed = mutableListOf<Pair<AxisLabel, Float>>()
    val taken = mutableListOf<ClosedFloatingPointRange<Float>>()
    for (label in labels.sortedBy { it.rank }) {
        val wide = width(label.text)
        val left = (frame.x(label.index) - if (isCentred) wide / 2 else 1f).coerceAtMost(frame.right - wide).coerceAtLeast(0f)
        val space = left - 6..left + wide + 6
        if (taken.any { it.start < space.endInclusive && space.start < it.endInclusive }) continue
        taken += space
        placed += label to left
    }
    return placed
}
