package com.hussainn7.equilibrium.widget.face

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.hussainn7.equilibrium.ui.design.fixedStyle
import kotlin.math.ceil
import kotlin.math.floor

/** A measured piece of text. Measured in pixels, placed in dp. */
class Lettering(private val layout: TextLayoutResult, private val density: Density, private val size: Float) {
    val width: Float = (0 until layout.lineCount).maxOf { layout.getLineRight(it) } / density.density
    private val firstBaseline = layout.firstBaseline / density.density
    private val lastBaseline = layout.lastBaseline / density.density

    /** From the top of the capitals in the first line to the last baseline. What the eye centres. */
    val height: Float get() = CAPITALS * size + lastBaseline - firstBaseline
    val isWhole: Boolean get() = !layout.hasVisualOverflow && layout.multiParagraph.minIntrinsicWidth <= layout.layoutInput.constraints.maxWidth

    /** @param top where the capitals of the first line begin. */
    fun draw(scope: DrawScope, left: Float, top: Float) {
        val origin = Offset(left, top + CAPITALS * size - firstBaseline)
        scope.scale(1 / density.density, origin) { drawText(layout, topLeft = origin) }
    }

    private companion object {
        /** Height of a capital in National Park. */
        const val CAPITALS = 0.7f
    }
}

/** Writes in National Park. [density] carries the text size chosen on the phone. */
class Pen(private val measurer: TextMeasurer, private val density: Density) {
    fun write(text: AnnotatedString, size: Float, weight: Int, color: Color, maxWidth: Float = Float.MAX_VALUE, maxLines: Int = 1): Lettering {
        val style = fixedStyle(size.sp, weight, color).copy(lineHeight = (size * 1.18f).sp, lineBreak = LineBreak.Heading)
        val width = if (maxWidth == Float.MAX_VALUE) Constraints.Infinity else floor(maxWidth * density.density).toInt().coerceAtLeast(1)
        val layout = measurer.measure(
            text, style, TextOverflow.Ellipsis, softWrap = maxLines > 1, maxLines = maxLines,
            constraints = Constraints(maxWidth = width), density = density,
        )
        val grown = with(density) { size.sp.toPx() } / density.density
        return Lettering(layout, density, grown)
    }

    fun write(text: String, size: Float, weight: Int, color: Color): Lettering = write(AnnotatedString(text), size, weight, color)

    /** As large as the space allows, up to [size]. Takes a second line before the words get small. */
    fun fit(text: AnnotatedString, size: Float, weight: Int, color: Color, maxWidth: Float, maxHeight: Float, maxLines: Int = 1): Lettering {
        fun attempt(factor: Float, lines: Int) = write(text, size * factor, weight, color, maxWidth, lines)
            .takeIf { it.isWhole && it.height <= maxHeight }

        val steps = generateSequence(1f) { it - 0.03f }.takeWhile { it >= SMALLEST }
        if (maxLines > 1) {
            steps.takeWhile { it > 0.9f }.firstNotNullOfOrNull { attempt(it, 1) }?.let { return it }
            steps.firstNotNullOfOrNull { attempt(it, maxLines) }?.let { return it }
        }
        return steps.firstNotNullOfOrNull { attempt(it, 1) }
            ?: write(text, size * SMALLEST, weight, color, ceil(maxWidth), maxLines)
    }

    fun fit(text: String, size: Float, weight: Int, color: Color, maxWidth: Float, maxHeight: Float = Float.MAX_VALUE, maxLines: Int = 1) =
        fit(AnnotatedString(text), size, weight, color, maxWidth, maxHeight, maxLines)

    private companion object {
        const val SMALLEST = 0.6f
    }
}
