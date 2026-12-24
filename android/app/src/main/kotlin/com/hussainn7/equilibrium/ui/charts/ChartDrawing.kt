package com.hussainn7.equilibrium.ui.charts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.hussainn7.equilibrium.ui.design.Palette
import com.hussainn7.equilibrium.ui.design.bubblePath

/**
 * What every chart is made of. Draw with it inside [DayChart], or inside
 * [com.hussainn7.equilibrium.ui.design.inDp]: all measures are in dp.
 */
class ChartPen(val scope: DrawScope, val frame: ChartFrame, val palette: Palette, val letters: Lettering) {
    fun bar(x: Float, y: Float, width: Float, height: Float, color: Color) = scope.drawRect(color, Offset(x, y), Size(width, height))

    /** Centred on [x]. */
    fun post(x: Float, top: Float, bottom: Float, width: Float, color: Color) = bar(x - width / 2, top, width, bottom - top, color)

    /** Centred on [y]. */
    fun cap(x: Float, y: Float, width: Float, thickness: Float = 1.5f, color: Color = palette.ink) =
        bar(x - width / 2, y - thickness / 2, width, thickness, color)

    fun text(
        text: String, at: Offset, anchor: Offset = Offset.Zero, color: Color = palette.ink2, size: Float = letters.size, weight: Int = 500,
    ) = letters.draw(scope, text, at, color, anchor, size, weight)

    fun bubble(center: Offset, width: Float = 16f, height: Float = 12f, rim: Float = 1.5f) {
        val path = bubblePath(center, Size(width, height))
        scope.drawPath(path, palette.air)
        scope.drawPath(path, palette.rim, style = Stroke(rim))
    }

    /** A blue point on a line. The ring keeps it apart from what it crosses. */
    fun dot(center: Offset, isRinged: Boolean = true) {
        if (isRinged) scope.drawCircle(palette.enamel, 6f, center)
        scope.drawCircle(palette.steel, if (isRinged) 4f else 2.5f, center)
    }

    /** Your usual range across the whole width, between two heights. */
    fun band(from: Float, to: Float) {
        val top = minOf(from, to)
        val bottom = maxOf(from, to)
        bar(0f, top, frame.right, bottom - top, palette.band)
        for (y in listOf(top, bottom)) bar(0f, y - 0.5f, frame.right, 1f, palette.spiritEdge.copy(alpha = 0.75f))
    }

    /** Labelled lines, the lowest one in ink. */
    fun graduate(scale: ChartScale, labels: List<String>) {
        scale.ticks.forEachIndexed { i, tick ->
            val y = frame.y(scale.position(tick))
            val isBase = tick == scale.low
            bar(0f, y - if (isBase) 0.6f else 0.375f, frame.right, if (isBase) 1.2f else 0.75f, if (isBase) palette.ink else palette.line)
            value(labels[i], y)
        }
        if (scale.ticks.firstOrNull() != scale.low) bar(0f, frame.bottom - 0.6f, frame.right, 1.2f, palette.ink)
    }

    /** A label on the right, at a height. */
    fun value(label: String, y: Float) = text(label, Offset(frame.width, y), Offset(1f, 0.5f))

    /** Follows the finger. */
    fun hairline(x: Float, top: Float = 0f) = bar(x - 0.5f, top, 1f, frame.bottom - top, palette.steel)

    /**
     * The value of each day, written under its name. Only for a week, and only when all of
     * them fit. Needs [valueRow] more room below.
     */
    fun values(words: List<String>) {
        val size = valueSize(letters.size)
        if (!frame.isWeek || words.any { letters.width(it, size, 600) >= frame.column - 4 }) return
        words.forEachIndexed { i, word ->
            text(word, Offset(frame.x(i), frame.bottom + ChartDays.height(letters.size) + 1), Offset(0.5f, 0f), palette.ink, size, 600)
        }
    }

    companion object {
        private fun valueSize(text: Float) = text + 2

        /** Height of the row of [values]. */
        fun valueRow(text: Float): Float = valueSize(text) + 6
    }
}
