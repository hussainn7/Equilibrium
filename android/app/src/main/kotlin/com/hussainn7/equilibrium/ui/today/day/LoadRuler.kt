package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.charts.ChartFrame
import com.hussainn7.equilibrium.ui.charts.ChartPen
import com.hussainn7.equilibrium.ui.charts.rememberLettering
import com.hussainn7.equilibrium.ui.design.inDp
import com.hussainn7.equilibrium.ui.design.palette
import kotlin.math.max
import kotlin.math.round
import kotlin.math.roundToInt

private const val LONG = 46f
private const val SHORT = 20f

/** Lines of the same width need whole pixels. */
private fun DrawScope.snapped(x: Float): Float = round(x * density) / density

/**
 * The load as a ruler: one line per point, long ones for workouts and short ones for the rest
 * of the day.
 */
@Composable
fun LoadRuler(shares: List<LoadShare>, typical: Double?, growth: () -> Float, modifier: Modifier = Modifier) {
    val colors = palette
    val letters = rememberLettering()
    // The day itself comes first, workouts stand on top of it.
    val ordered = remember(shares) { shares.sortedBy { it.isWorkout }.filter { it.points > 0 } }
    val top = if (ordered.any { it.isWorkout }) letters.size + 14 else 4f
    val height = top + LONG + letters.size + 20
    Canvas(modifier.fillMaxWidth().height(height.dp)) {
        inDp { width, _ ->
            ChartPen(this, ChartFrame(width, height, 1, letters.size, gutter = 0f, footer = letters.size + 20), colors, letters)
                .drawLoad(ordered, typical, top, growth())
        }
    }
}

private fun ChartPen.drawLoad(shares: List<LoadShare>, typical: Double?, top: Float, growth: Float) {
    val width = frame.width
    val baseline = frame.bottom
    val unit = width / 100
    var point = 0
    var free = 0f
    for (share in shares) {
        val from = point * unit
        val to = (point + share.points) * unit
        val length = (if (share.isWorkout) LONG else SHORT) * growth
        for (i in point until point + share.points) {
            post(scope.snapped((i + 0.5f) * unit), baseline - length, baseline, 1.7f, if (share.isWorkout) palette.steel else palette.steel2)
        }
        point += share.points
        if (!share.isWorkout) continue

        val y = top - 7
        val left = from + 0.6f
        val right = max(to - 0.6f, from + 6)
        val bracket = Path().apply {
            moveTo(left, y + 5)
            lineTo(left, y)
            lineTo(right, y)
            lineTo(right, y + 5)
        }
        scope.drawPath(bracket, palette.ink, style = Stroke(1.4f))
        val half = letters.width(share.name, weight = 600) / 2
        val middle = ((left + right) / 2).coerceAtMost(width - half).coerceAtLeast(half)
        if (middle - half >= free) {
            text(share.name, Offset(middle, y - 2), Offset(0.5f, 1f), palette.ink, weight = 600)
            free = middle + half + 8
        }
    }

    bar(0f, baseline - 0.6f, width, 1.2f, palette.ink)
    for (mark in 0..100 step 5) {
        val isMajor = mark % 10 == 0
        bar((mark * unit).coerceAtMost(width - 1) - 0.4f, baseline, if (isMajor) 1.25f else 0.9f, if (isMajor) 8f else 4f, palette.tick)
    }
    val under = baseline + 15
    text("0", Offset(0f, under))
    text("100", Offset(width, under), Offset(1f, 0f))
    // The long mark says what it is, like the one under the vial.
    val place = ((typical ?: 50.0) * unit).toFloat()
    val words = if (typical == null) "50" else "Typical day"
    if (typical != null) post(place, baseline, baseline + 13, 2.4f, palette.ink)
    val half = letters.width(words) / 2
    val last = width - letters.width("100") - 8 - half
    text(words, Offset(place.coerceAtLeast(letters.width("0") + 8 + half).coerceAtMost(last), under), Offset(0.5f, 0f))
}

/**
 * Minutes as lines: one line stands for the same time in every row, and harder work gets
 * longer lines.
 *
 * @param step minutes per line.
 * @param span minutes across the whole width.
 */
@Composable
fun ZoneLines(zone: ZoneTime, step: Int, span: Double, growth: () -> Float, modifier: Modifier = Modifier) {
    val colors = palette
    Canvas(modifier.fillMaxWidth().height(26.dp)) {
        inDp { width, height ->
            fun x(minutes: Double) = ((minutes / span).coerceAtMost(1.0) * width).toFloat()
            fun bar(x: Float, y: Float, width: Float, height: Float, color: Color) =
                drawRect(color, Offset(x, y), Size(width, height))
            val baseline = height - 1
            if (zone.usual != null && zone.usual.endInclusive >= 1) {
                val left = x(zone.usual.start)
                val right = max(x(zone.usual.endInclusive), left + 2)
                bar(left, 0f, right - left, baseline, colors.band)
                for (edge in listOf(left, right)) bar(edge - 0.5f, 0f, 1f, baseline, colors.spiritEdge.copy(alpha = 0.75f))
            }
            val count = if (zone.minutes > 0) (zone.minutes / step).roundToInt().coerceAtLeast(1) else 0
            val length = (7 + zone.zone * 3.2f) * growth()
            for (i in 0 until count) bar(snapped(x((i + 0.5) * step)) - 0.85f, baseline - length, 1.7f, length, colors.steel)
            bar(0f, baseline - 0.4f, width, 1f, colors.ink)
        }
    }
}
