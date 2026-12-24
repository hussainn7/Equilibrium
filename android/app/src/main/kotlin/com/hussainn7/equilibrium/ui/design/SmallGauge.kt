package com.hussainn7.equilibrium.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.abs

private fun DrawScope.bubble(palette: Palette, x: Float, y: Float, size: Size, line: Float) {
    val path = bubblePath(Offset(x, y), size)
    drawPath(path, palette.air)
    drawPath(path, palette.rim, style = Stroke(line))
}

/**
 * Any value against your usual range. The marks are the range, the tick is your usual, the
 * bubble is now. Everything is 0…1 along the gauge.
 *
 * @param isOpen still learning, so no range yet.
 */
@Composable
fun SmallGauge(
    value: Float?,
    modifier: Modifier = Modifier,
    low: Float = 0.28f,
    high: Float = 0.72f,
    usual: Float? = 0.5f,
    isOpen: Boolean = false,
) {
    val colors = palette
    Canvas(modifier.height(26.dp)) {
        inDp { width, _ ->
            val h = 14f
            val y = 3f
            fun x(t: Float) = 8 + t.coerceIn(0f, 1f) * (width - 16)
            val glass = VialSpec(Rect(Offset(0.5f, y), Size(width - 1, h)), 1f, 5f, Size(13f, 9f), 0f, 1.5f, isFlat = true).glass()
            if (isOpen) {
                drawPath(glass, colors.tick, style = Stroke(1f))
            } else {
                drawPath(glass, colors.off)
                drawRect(colors.spirit, Offset(x(low), y + 0.5f), Size(x(high) - x(low), h - 1))
                for (mark in listOf(low, high)) drawRect(colors.ink, Offset(x(mark) - 0.75f, y - 2.5f), Size(1.5f, h + 5))
            }
            if (usual != null) drawRect(colors.ink, Offset(x(usual) - 0.9f, y + h + 2.5f), Size(1.8f, 6f))
            if (value != null) bubble(colors, x(value), y + h / 2, Size(13f, 9f), 1.4f)
        }
    }
}

/** Puts a value on the gauge so that the usual range always fills the middle. */
fun gaugePosition(value: Double, low: Double, high: Double): Float =
    if (high > low) 0.28f + ((value - low) / (high - low)).toFloat() * 0.44f else 0.5f

/**
 * Bubbles between two lines, one per vital. A bubble outside the band is worth a look.
 *
 * @param positions −1…1 is the usual range from bottom to top; null when there is no value.
 */
@Composable
fun VitalsGlyph(positions: List<Double?>, modifier: Modifier = Modifier) {
    val colors = palette
    Canvas(modifier.size((positions.size * 11 + 3).dp, 24.dp)) {
        inDp { width, _ ->
            drawRect(colors.band, Offset(0f, 6f), Size(width, 12f))
            for (y in listOf(6f, 18f)) drawRect(colors.ink, Offset(0f, y - 0.65f), Size(width, 1.3f))
            positions.forEachIndexed { i, position ->
                if (position == null) return@forEachIndexed
                // Usual values stay clear of the lines, others clearly cross them.
                val offset = if (abs(position) <= 1) position.toFloat() * 2.6f else if (position > 0) 9f else -9f
                bubble(colors, 7f + i * 11, 12 - offset, Size(8f, 6f), 1.3f)
            }
        }
    }
}

/** Little drawings for the keys under charts. */
enum class KeyMark(val width: Int) {
    BUBBLE(16), RANGE(16), TYPICAL(4), BAND(16), LINE(16), LINES(12), BRACKET(16),

    /** A typical day as a line across a chart. */
    TYPICAL_LINE(18),
    BED_TO_WAKE(10),

    /** Something that adds up over a day. */
    AMOUNT(10),
}

@Composable
fun KeyMark(mark: KeyMark, modifier: Modifier = Modifier) {
    val colors = palette
    Canvas(modifier.size(mark.width.dp, 16.dp)) {
        inDp { w, h ->
            val mid = h / 2
            when (mark) {
                KeyMark.BUBBLE -> bubble(colors, 8f, mid, Size(14f, 10f), 1.4f)
                KeyMark.RANGE -> {
                    drawRect(colors.spirit, Offset(3f, mid - 5), Size(w - 6, 10f))
                    for (x in listOf(1.2f, w - 2.8f)) drawRect(colors.ink, Offset(x, mid - 7), Size(1.6f, 14f))
                }
                KeyMark.TYPICAL -> drawLine(
                    colors.ink, Offset(w / 2, 0f), Offset(w / 2, h), 1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.5f, 2.5f)),
                )
                KeyMark.BAND -> {
                    drawRect(colors.band, Offset(0f, mid - 6), Size(w, 12f))
                    for (y in listOf(mid - 6, mid + 5)) drawRect(colors.spiritEdge, Offset(0f, y), Size(w, 1f))
                }
                KeyMark.LINE -> {
                    val path = Path().apply {
                        moveTo(0f, mid + 3)
                        lineTo(5f, mid - 2)
                        lineTo(10f, mid + 2)
                        lineTo(w, mid - 4)
                    }
                    drawPath(path, colors.steel, style = Stroke(2f, join = StrokeJoin.Round))
                }
                KeyMark.LINES -> for ((x, y, length) in listOf(Triple(2f, 3f, 9f), Triple(6f, 0f, 11f), Triple(10f, 5f, 9f))) {
                    drawRect(colors.steel, Offset(x - 0.85f, mid - 7 + y), Size(1.7f, length))
                }
                KeyMark.BRACKET -> {
                    val path = Path().apply {
                        moveTo(1f, mid + 4)
                        lineTo(1f, mid - 3)
                        lineTo(w - 1, mid - 3)
                        lineTo(w - 1, mid + 4)
                    }
                    drawPath(path, colors.ink, style = Stroke(1.4f))
                }
                KeyMark.TYPICAL_LINE -> drawLine(
                    colors.ink, Offset(0f, mid), Offset(w, mid), 1.3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.5f, 3f)),
                )
                KeyMark.BED_TO_WAKE -> {
                    drawRect(colors.steel, Offset(w / 2 - 2, 1f), Size(4f, h - 2))
                    for (y in listOf(1f, h - 1)) drawRect(colors.ink, Offset(w / 2 - 4, y - 0.75f), Size(8f, 1.5f))
                }
                KeyMark.AMOUNT -> {
                    drawRect(colors.steel, Offset(w / 2 - 2, 2f), Size(4f, h - 2))
                    drawRect(colors.ink, Offset(w / 2 - 4, 1.25f), Size(8f, 1.5f))
                }
            }
        }
    }
}
