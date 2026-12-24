package com.hussainn7.equilibrium.widget.face

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import com.hussainn7.equilibrium.ui.design.Palette
import com.hussainn7.equilibrium.ui.design.VialReading
import com.hussainn7.equilibrium.ui.design.VialSize
import com.hussainn7.equilibrium.ui.design.groove
import com.hussainn7.equilibrium.ui.design.staticVial
import com.hussainn7.equilibrium.widget.Reading
import kotlin.math.round

/** One way to lay out a widget. */
interface Face {
    /** How much larger than the design everything is drawn in a widget of this size, in dp. */
    fun zoom(width: Float, height: Float): Float

    fun draw(board: Board)

    /** Recovery, Sleep and Load stand in the lower third, each with a screen of its own. */
    val hasValues: Boolean get() = false
}

/** The housing of one widget while it is being drawn. Everything is in dp. */
class Board(val scope: DrawScope, val width: Float, val height: Float, val colors: Palette, val pen: Pen) {
    fun housing() = scope.drawRect(Brush.verticalGradient(listOf(colors.lit, colors.enamel), 0f, height), Offset.Zero, Size(width, height))

    /** Text whose capitals begin at [top]. */
    fun Lettering.under(left: Float, top: Float) = draw(scope, left, top)

    /** Text whose capitals are centred on a line. */
    fun Lettering.at(left: Float, middle: Float) = draw(scope, left, middle - height / 2)

    fun Lettering.endingAt(right: Float, middle: Float) = at(right - width, middle)

    /**
     * The groove from edge to edge with the vial in it, as on Today. The scale stands below it.
     *
     * @param zoom draws only this part larger, for widgets with height to spare.
     */
    fun grooveAndVial(reading: Reading, size: VialSize, top: Float, zoom: Float = 1f) {
        val margin = if (size == VialSize.SMALL) 8f else MARGIN
        scope.scale(zoom, Offset(0f, top)) {
            translate(top = top) { groove(colors, 0f, grooveHeight(size), width / zoom) }
        }
        vialOf(reading, size, margin, top, width - 2 * margin, zoom)
    }

    /** Today's vial with its scale. Data that is hours old lets it step back. */
    fun vialOf(reading: Reading, size: VialSize, left: Float, top: Float, width: Float, zoom: Float = 1f) =
        if (reading.isStale) faded { vial(reading.vial, size, left, top, width, zoom) } else vial(reading.vial, size, left, top, width, zoom)

    fun vial(vial: VialReading, size: VialSize, left: Float, top: Float, width: Float, zoom: Float) =
        scope.scale(zoom, Offset(left, top)) { translate(left, top) { staticVial(vial, size, colors, width / zoom, step = 10) } }

    private fun faded(drawing: () -> Unit) = scope.drawIntoCanvas {
        it.saveLayer(Rect(0f, 0f, width, height), Paint().apply { alpha = 0.6f })
        drawing()
        it.restore()
    }

    /** Fine lines that lie on whole pixels stay sharp. */
    fun crisp(y: Float): Float = round(y * scope.density) / scope.density

    companion object {
        const val MARGIN = 16f

        fun grooveHeight(size: VialSize): Float = if (size == VialSize.SMALL) 54f else 53f
    }
}
