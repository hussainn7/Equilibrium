package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.model.Workout
import com.hussainn7.equilibrium.core.model.minutesBetween
import com.hussainn7.equilibrium.ui.charts.ChartFrame
import com.hussainn7.equilibrium.ui.charts.ChartPen
import com.hussainn7.equilibrium.ui.charts.growsIn
import com.hussainn7.equilibrium.ui.charts.rememberGrowth
import com.hussainn7.equilibrium.ui.charts.rememberLettering
import com.hussainn7.equilibrium.ui.charts.scrub
import com.hussainn7.equilibrium.ui.design.inDp
import com.hussainn7.equilibrium.ui.design.palette
import java.time.Instant
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/** A workout on the chart: its name, and where it lies in minutes from midnight. */
internal class HeartWorkout(val name: String, val start: Double, val end: Double, val top: Double) {
    companion object {
        /** Earliest first. */
        fun all(workouts: List<Workout>, midnight: Instant, heart: HeartDay): List<HeartWorkout> = workouts.sortedBy { it.start }.map { workout ->
            val start = minutesBetween(midnight, workout.start)
            val end = minutesBetween(midnight, workout.end)
            val covered = heart.lines.filterIndexed { i, _ -> (i + 1) * HeartDay.STEP > start && i * HeartDay.STEP < end }
            HeartWorkout(workout.name, start, end, covered.mapNotNull { it?.high }.maxOrNull() ?: workout.averageHR ?: 120.0)
        }
    }
}

/**
 * Heart rate from midnight to midnight: one line per ten minutes from the lowest to the
 * highest value, over the band where it usually is at that time.
 *
 * @param now minutes since midnight, only for today.
 * @param cursor 0…1 along the day while a finger reads the chart.
 */
@Composable
internal fun HeartChart(
    heart: HeartDay, workouts: List<HeartWorkout>, now: Double?, cursor: () -> Float?, onCursor: (Float?) -> Unit, modifier: Modifier = Modifier,
) {
    val colors = palette
    val letters = rememberLettering()
    val growth = rememberGrowth()
    val gutter = remember(letters) { letters.gutter(listOf("150")) }
    val top = if (workouts.isEmpty()) 8f else letters.size + 11
    val footer = letters.size + 15
    val height = top + PLOT + footer
    Canvas(
        modifier.fillMaxWidth().height(height.dp).then(if (heart === HeartDay.Empty) Modifier else Modifier.growsIn(growth))
            // One tick when the reading starts; one for every ten minutes would only buzz.
            .scrub(target = { _, _ -> 0 }) { x, width -> onCursor(x?.let { (it / (width - gutter)).coerceIn(0f, 1f) }) },
    ) {
        inDp { width, _ ->
            val pen = ChartPen(this, ChartFrame(width, height, 1, letters.size, gutter, footer), colors, letters)
            HeartDrawing(pen, heart, top).draw(workouts, now, growth.value, cursor())
        }
    }
}

private const val PLOT = 118f

private class HeartDrawing(private val pen: ChartPen, private val heart: HeartDay, private val top: Float) {
    private val width = pen.frame.right
    private val bottom = pen.frame.bottom
    private val low = min(40.0, (heart.lowest ?: 40.0) - 4)
    private val high = max(170.0, (heart.peak ?: 170.0) + 6)

    private fun x(minute: Double) = (minute / 1440 * width).toFloat()
    private fun y(bpm: Double) = bottom - ((bpm - low) / (high - low) * PLOT).toFloat()

    /** Lines of the same width need whole pixels. */
    private fun snapped(x: Float): Float = with(pen.scope) { round(x * density) / density }

    fun draw(workouts: List<HeartWorkout>, now: Double?, growth: Float, cursor: Float?) = with(pen) {
        heart.usual?.let { drawBand(it) }
        for (bpm in 50..high.toInt() step 50) {
            bar(0f, y(bpm.toDouble()) - 0.4f, width, 0.8f, palette.line)
            value("$bpm", y(bpm.toDouble()))
        }
        heart.lines.forEachIndexed { i, line ->
            if (line == null) return@forEachIndexed
            val length = max(2.5f, y(line.low) - y(line.high)) * growth
            post(snapped(x((i + 0.5) * HeartDay.STEP)), y(line.low) - length, y(line.low), 1.5f, palette.steel)
        }
        drawWorkouts(workouts)
        if (now != null && now < 1435 && cursor == null) drawNow(x(now), workouts.isEmpty())
        drawHours()
        if (cursor != null) hairline(snapped(cursor * width), top - 4)
    }

    private fun drawBand(band: HeartBand) {
        var run = mutableListOf<Triple<Float, Float, Float>>()
        fun close() {
            val points = run
            run = mutableListOf()
            if (points.size < 2) return
            fun edge(height: (Triple<Float, Float, Float>) -> Float) = Path().apply {
                points.forEachIndexed { i, point -> if (i == 0) moveTo(point.first, height(point)) else lineTo(point.first, height(point)) }
            }
            val area = edge { it.third }.apply {
                for (point in points.asReversed()) lineTo(point.first, point.second)
                close()
            }
            pen.scope.drawPath(area, pen.palette.band)
            for (line in listOf(edge { it.second }, edge { it.third })) {
                pen.scope.drawPath(line, pen.palette.spiritEdge.copy(alpha = 0.75f), style = Stroke(1f))
            }
        }
        band.parts.forEachIndexed { i, part ->
            if (part == null) return@forEachIndexed close()
            // The band reaches from edge to edge, not from the middle of the first half hour.
            val minute = when (i) {
                0 -> 0.0
                band.parts.lastIndex -> 1440.0
                else -> (i + 0.5) * HeartBand.STEP
            }
            run += Triple(x(minute), y(part.low), y(part.high))
        }
        close()
    }

    private fun drawWorkouts(workouts: List<HeartWorkout>) = with(pen) {
        var free = 0f
        for (workout in workouts) {
            val left = max(0f, x(workout.start) - 1.5f)
            val right = min(width, max(x(workout.end) + 1.5f, left + 7))
            val ceiling = max(top, y(workout.top) - 13)
            val bracket = Path().apply {
                moveTo(left, ceiling + 6)
                lineTo(left, ceiling)
                lineTo(right, ceiling)
                lineTo(right, ceiling + 6)
            }
            scope.drawPath(bracket, palette.ink, style = Stroke(1.4f))
            val half = letters.width(workout.name, weight = 600) / 2
            val middle = ((left + right) / 2).coerceAtMost(width - half).coerceAtLeast(half)
            // Two workouts close together: the second keeps its bracket and leaves its name to the list.
            if (middle - half < free) continue
            text(workout.name, Offset(middle, ceiling - 3), Offset(0.5f, 1f), palette.ink, weight = 600)
            free = middle + half + 8
        }
    }

    private fun drawNow(x: Float, hasRoom: Boolean) = with(pen) {
        scope.drawLine(palette.steel, Offset(x, top), Offset(x, bottom), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 3f)))
        if (hasRoom && x + 50 < width) text("Now", Offset(x + 7, top + letters.size * 0.75f), Offset(0f, 0.5f), palette.steel, weight = 650)
    }

    private fun drawHours() = with(pen) {
        bar(0f, bottom - 0.6f, width, 1.2f, palette.ink)
        for (hour in 0..24) {
            val isMajor = hour % 6 == 0
            val x = hour / 24f * width
            bar(x - if (isMajor) 0.6f else 0.45f, bottom, if (isMajor) 1.25f else 0.9f, if (isMajor) 8f else 4f, palette.tick)
            // Large text keeps the first, the middle and the last hour.
            if (!isMajor || letters.size >= 17 && hour % 12 != 0) continue
            val anchor = if (hour == 0) 0f else if (hour == 24) 1f else 0.5f
            text(hourLabel(hour), Offset(x, bottom + 10), Offset(anchor, 0f))
        }
    }
}
