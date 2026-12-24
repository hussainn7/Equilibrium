package com.hussainn7.equilibrium.ui.charts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.hussainn7.equilibrium.ui.shell.LocalApp

enum class TrendStyle {
    /** Something measured, such as resting heart rate. */
    LINE,

    /** Something that adds up over a day, such as sleep: a line from zero for each day. */
    AMOUNTS,
}

/**
 * One value per day over your usual band. A bubble marks the last day, and a finger on the
 * chart reads off any other.
 *
 * @param points oldest first, one entry per day. Null leaves a gap; nothing is drawn across it.
 * @param name what TalkBack calls the values.
 * @param usual your usual range.
 * @param scale null fits the scale to the values.
 * @param finest smallest step between two labels, for values with decimals.
 * @param span 7 when each point stands for a week.
 * @param format for the axis and the row of values.
 * @param exact for TalkBack, where the axis rounds too much.
 * @param showsValues writes each value under its day. Only for a week, and only when all of them fit.
 */
@Composable
fun TrendChart(
    points: List<Pair<String, Double?>>,
    name: String,
    selection: ChartSelection,
    modifier: Modifier = Modifier,
    usual: ClosedFloatingPointRange<Double>? = null,
    scale: ChartScale? = null,
    finest: Double = 1.0,
    style: TrendStyle = TrendStyle.LINE,
    span: Int = 1,
    format: (Double) -> String = Say::whole,
    exact: (Double) -> String = format,
    showsValues: Boolean = false,
    height: Float = 128f,
) {
    val today = LocalApp.current.today
    val axis = remember(points, today, span) { ChartDays(points.map { it.first }, today, span) }
    val shown = remember(points, usual, scale, finest, style) {
        val values = points.mapNotNull { it.second }
        scale ?: when (style) {
            TrendStyle.LINE -> ChartScale.fitting(values, usual, finest)
            TrendStyle.AMOUNTS -> ChartScale.fromZero(values + listOfNotNull(usual?.endInclusive))
        }
    }
    val labels = remember(shown, format) { shown.ticks.map(format) }
    val spoken = remember(axis, usual, exact) { "$name. " + trendWords(points, axis::name, usual, exact) }
    val writesValues = showsValues && points.size <= 8
    val values = remember(points, format) { points.map { (_, value) -> value?.let(format).orEmpty() } }

    DayChart(axis, labels, selection, spoken, height, modifier, hasValueRow = writesValues) { growth ->
        if (usual != null) band(frame.y(shown.position(usual.start)), frame.y(shown.position(usual.endInclusive)))
        graduate(shown, labels)
        axis.draw(this)
        if (writesValues) values(values)
        val places = points.mapIndexed { i, (_, value) -> value?.let { Offset(frame.x(i), frame.y(shown.position(it) * growth)) } }
        if (style == TrendStyle.LINE) drawLine(places) else drawAmounts(places)
        val selected = points.indexOfFirst { it.first == selection.day }
        if (selected >= 0) {
            hairline(frame.x(selected))
            places[selected]?.takeIf { selected != points.lastIndex }?.let { dot(it) }
        }
        places.lastOrNull()?.let { bubble(it) }
    }
}

private fun ChartPen.drawLine(places: List<Offset?>) {
    val line = Path()
    var isOpen = false
    for (place in places) {
        if (place != null) if (isOpen) line.lineTo(place.x, place.y) else line.moveTo(place.x, place.y)
        isOpen = place != null
    }
    scope.drawPath(line, palette.steel, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    places.forEachIndexed { i, place ->
        if (place == null) return@forEachIndexed
        val isAlone = places.getOrNull(i - 1) == null && places.getOrNull(i + 1) == null
        if (frame.isWeek) dot(place) else if (isAlone) dot(place, isRinged = false)
    }
}

private fun ChartPen.drawAmounts(places: List<Offset?>) {
    val width = (frame.column * 0.36f).coerceIn(2f, 5f)
    val cap = minOf(12f, frame.column * 0.72f)
    places.forEachIndexed { i, place ->
        if (place == null) return@forEachIndexed
        post(place.x, place.y, maxOf(place.y, frame.bottom), width, if (i == places.lastIndex) palette.steel else palette.steel2)
        cap(place.x, place.y, cap)
    }
}

/** "Since 3 Nov. Today: 52. Lowest 49, Tue 2 Dec. Highest 58, Sat 6 Dec. Your usual is 50 to 55." */
internal fun trendWords(
    points: List<Pair<String, Double?>>, day: (String) -> String, usual: ClosedFloatingPointRange<Double>?, write: (Double) -> String,
): String {
    val known = points.mapNotNull { (key, value) -> value?.let { key to it } }
    if (known.isEmpty()) return "No values yet."
    val (lastDay, last) = known.last()
    val parts = mutableListOf("${day(lastDay)}: ${write(last)}.")
    if (known.size > 1) {
        parts.add(0, "Since ${day(known.first().first)}.")
        val (lowDay, low) = known.minBy { it.second }
        val (highDay, high) = known.maxBy { it.second }
        parts += "Lowest ${write(low)}, ${day(lowDay)}. Highest ${write(high)}, ${day(highDay)}."
    }
    if (usual != null) parts += "Your usual is ${write(usual.start)} to ${write(usual.endInclusive)}."
    return parts.joinToString(" ")
}
