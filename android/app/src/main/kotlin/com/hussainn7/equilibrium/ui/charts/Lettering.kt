package com.hussainn7.equilibrium.ui.charts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.hussainn7.equilibrium.ui.design.fixedStyle
import kotlin.math.max

/**
 * Words in a drawing. Each one is measured once and painted from then on, so following a
 * finger costs no text layout.
 *
 * @param size of labels, in dp.
 */
class Lettering(private val measurer: TextMeasurer, density: Float, val size: Float) {
    // One sp is one dp here: the size already carries the text size of the phone.
    private val paper = Density(density, 1f)
    private val words = HashMap<Triple<String, Float, Int>, TextLayoutResult>()

    private fun word(text: String, size: Float, weight: Int): TextLayoutResult = words.getOrPut(Triple(text, size, weight)) {
        measurer.measure(text, fixedStyle(size.sp, weight, Color.Unspecified), density = paper, maxLines = 1, softWrap = false)
    }

    fun width(text: String, size: Float = this.size, weight: Int = 500): Float = word(text, size, weight).size.width / paper.density

    /** Room for the longest value on the right of a chart. */
    fun gutter(labels: List<String>): Float = max(36 * size / 13, 12 + (labels.maxOfOrNull { width(it) } ?: 0f))

    /**
     * @param anchor which part of the word sits at [at]: 0 is its left or top edge, 1 its
     * right or bottom edge.
     */
    fun draw(
        scope: DrawScope, text: String, at: Offset, color: Color,
        anchor: Offset = Offset.Zero, size: Float = this.size, weight: Int = 500,
    ) = with(scope) {
        if (text.isEmpty()) return@with
        val word = word(text, size, weight)
        val place = at - Offset(word.size.width * anchor.x, word.size.height * anchor.y) / paper.density
        // Words are measured in pixels, drawings are in dp.
        scale(1 / paper.density, place) { drawText(word, color, place) }
    }

    companion object {
        /** Text in a drawing stops growing here; the words around it never do. */
        const val LARGEST = 20f
    }
}

@Composable
fun rememberLettering(): Lettering {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    return remember(measurer, density) {
        Lettering(measurer, density.density, with(density) { 13.sp.toDp().value }.coerceAtMost(Lettering.LARGEST))
    }
}
