package com.hussainn7.equilibrium.ui.charts

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Where things sit in a chart, in dp: the drawing on the left, values on the right, days
 * below. Shared by all charts, so that two of them on top of each other line up.
 *
 * @param count how many days or weeks the chart shows.
 * @param text size of the labels.
 * @param gutter room for the values on the right, see [Lettering.gutter].
 * @param footer room for the days below, see [ChartDays.height].
 */
data class ChartFrame(val width: Float, val height: Float, val count: Int, val text: Float, val gutter: Float, val footer: Float) {
    /** Room for half a label and half a bubble above the highest value. */
    val top: Float get() = top(text)
    val bottom: Float get() = height - footer

    /** Where the drawing ends and the values begin. */
    val right: Float get() = max(1f, width - gutter)

    /**
     * A week has a column per day. Longer stretches run from edge to edge, with room for the
     * first and the last block.
     */
    val isWeek: Boolean get() = count <= 8
    val column: Float
        get() = if (isWeek) right / max(count, 1) else (right - lead - max(7f, lead)) / max(count - 1, 1)
    private val lead: Float get() = max(3f, right / max(count, 1) / 2)

    fun x(index: Int): Float = if (isWeek) (index + 0.5f) * column else lead + index * column

    /** @param position 0 at the bottom, 1 at the top. */
    fun y(position: Float): Float = bottom - position * (bottom - top)

    fun index(x: Float): Int {
        val raw = if (isWeek) floor(x / column).toInt() else ((x - lead) / column).roundToInt()
        return raw.coerceIn(0, max(count - 1, 0))
    }

    companion object {
        fun top(text: Float): Float = max(8f, text * 0.65f)
    }
}
