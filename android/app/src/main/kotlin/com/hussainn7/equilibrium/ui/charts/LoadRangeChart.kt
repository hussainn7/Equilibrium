package com.hussainn7.equilibrium.ui.charts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import com.hussainn7.equilibrium.core.model.rounded
import com.hussainn7.equilibrium.ui.shell.LocalApp
import kotlin.math.roundToInt

/** @param range null without a night. */
@Immutable
data class LoadDay(val day: String, val load: Double?, val range: ClosedFloatingPointRange<Double>?)

/**
 * The load of each day against the range that suited that day.
 *
 * @param days oldest first, one entry per day.
 * @param showsNumbers off when scores are hidden.
 */
@Composable
fun LoadRangeChart(
    days: List<LoadDay>,
    selection: ChartSelection,
    modifier: Modifier = Modifier,
    typical: Double? = null,
    span: Int = 1,
    showsNumbers: Boolean = true,
) {
    val today = LocalApp.current.today
    val axis = remember(days, today, span) { ChartDays(days.map { it.day }, today, span) }
    val labels = remember(showsNumbers) { loadScale.ticks.map { loadLabel(it, showsNumbers) } }
    val loads = remember(days) { days.map { day -> day.load?.let(Say::whole).orEmpty() } }
    val spoken = remember(axis, days, showsNumbers) { "Load against each day’s range. " + spoken(axis, days, showsNumbers) }
    val writesValues = showsNumbers && days.size <= 8

    DayChart(axis, labels, selection, spoken, 176f, modifier, hasValueRow = writesValues) { growth ->
        fun y(value: Double) = frame.y(loadScale.position(value))
        graduate(loadScale, labels)
        axis.draw(this)
        days.forEachIndexed { i, day -> day.range?.let { drawRange(frame.x(i), y(it.start), y(it.endInclusive), growth) } }
        if (typical != null) {
            val dashes = PathEffect.dashPathEffect(floatArrayOf(1.5f, 3.5f))
            scope.drawLine(palette.ink, Offset(0f, y(typical)), Offset(frame.right, y(typical)), 1f, pathEffect = dashes)
        }
        val selected = days.indexOfFirst { it.day == selection.day }
        if (selected >= 0) hairline(frame.x(selected))
        val width = (frame.column * 0.8f).coerceIn(5.5f, 18f)
        days.forEachIndexed { i, day ->
            if (day.load == null) return@forEachIndexed
            bubble(Offset(frame.x(i), frame.y(loadScale.position(day.load) * growth)), width, width * 0.72f, if (width < 10) 1.1f else 1.5f)
        }
        if (writesValues) values(loads)
    }
}

private val loadScale = ChartScale.covering(0.0..100.0, step = 50.0)

private fun loadLabel(value: Double, showsNumbers: Boolean): String = when {
    showsNumbers -> Say.whole(value)
    value == 0.0 -> "Easy"
    value == 100.0 -> "Hard"
    else -> ""
}

/** A lit block closed by two marks, opening from its middle. */
private fun ChartPen.drawRange(x: Float, low: Float, high: Float, growth: Float) {
    val middle = (low + high) / 2
    val half = (low - high) / 2 * growth
    val block = minOf(26f, frame.column * if (frame.isWeek) 0.6f else 0.78f)
    val mark = minOf(32f, frame.column * if (frame.isWeek) 0.73f else 0.94f)
    post(x, middle - half, middle + half, block, palette.spirit)
    for (y in listOf(middle - half, middle + half)) cap(x, y, mark, if (frame.isWeek) 1.6f else 1.2f)
}

private fun spoken(axis: ChartDays, days: List<LoadDay>, showsNumbers: Boolean): String {
    val known = days.filter { it.load != null && it.range != null }
    if (known.isEmpty()) return "No ranges yet."
    if (days.size > 8 || !showsNumbers) {
        val above = known.count { it.load!!.rounded() > it.range!!.endInclusive.rounded() }
        return "Above the range on $above of ${known.size} ${if (axis.span > 1) "weeks" else "days"}."
    }
    return known.joinToString(" ") {
        "${axis.name(it.day)}: ${it.load!!.roundToInt()}, range ${Say.whole(it.range!!.start)} to ${Say.whole(it.range.endInclusive)}."
    }
}
