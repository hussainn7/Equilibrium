package com.hussainn7.equilibrium.ui.design

import android.graphics.BlurMaskFilter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.VialReading.State

/** Where the moving parts of the vial are at one moment, in dp. */
data class VialFrame(
    val low: Float,
    val high: Float,
    val bubble: Float,
    /** The light under the bubble trails it a little. */
    val light: Float = bubble,
    /** 0…0.2, how far the bubble is stretched by its speed. */
    val stretch: Float = 0f,
)

/** Lets a drawing use dp for everything, whatever the screen. */
inline fun DrawScope.inDp(crossinline block: DrawScope.(width: Float, height: Float) -> Unit) {
    val width = size.width / density
    val height = size.height / density
    scale(density, pivot = Offset.Zero) { block(width, height) }
}

/** An ellipse with soft edges. */
private fun DrawScope.softEllipse(center: Offset, rx: Float, ry: Float, blur: Float, color: Color) = drawIntoCanvas {
    val paint = Paint().apply { this.color = color }
    paint.asFrameworkPaint().maskFilter = BlurMaskFilter(blur * 1.7f, BlurMaskFilter.Blur.NORMAL)
    it.drawOval(Rect(center.x - rx, center.y - ry, center.x + rx, center.y + ry), paint)
}

/**
 * Draws the vial itself: glass, liquid, marks and bubble. Used by the app and the widgets.
 * Call it inside [inDp].
 */
class VialDrawing(private val spec: VialSpec, private val reading: VialReading, private val palette: Palette) {
    private val glass = spec.glass()
    private val wall = spec.glass(spec.wall)
    private val r = spec.rect

    /** Everything at rest. */
    fun frame(scale: BalanceScale): VialFrame {
        var low = spec.x(scale.position(reading.low))
        var high = spec.x(scale.position(reading.high))
        // Marks that nearly touch are drawn apart; the label keeps the true numbers.
        val least = if (spec.isFlat) 8f else 14f
        if (high - low < least) {
            val middle = (low + high) / 2
            low = middle - least / 2
            high = middle + least / 2
        }
        return VialFrame(low, high, spec.x(scale.position(reading.load ?: 0.0)))
    }

    /** @param shine how far the reflection has moved; null leaves it out. */
    fun DrawScope.draw(f: VialFrame, shine: Float? = 0f) {
        if (!spec.isFlat) {
            softEllipse(Offset(r.center.x, r.bottom + spec.wall - 1), r.width * 0.485f, r.height * 0.09f, r.height * 0.07f, palette.contact)
            drawPath(wall, palette.glass)
            drawPath(wall, palette.glassLine, style = Stroke(0.75f))
        }
        if (reading.state == State.UNKNOWN) {
            drawPath(glass, palette.emptyGlass)
            drawPath(glass, palette.glassLine, style = Stroke(1f))
        } else {
            clipPath(glass) { inside(f) }
            if (reading.hasBubble) bubble(f)
            val dash = if (spec.isFlat) floatArrayOf(2.5f, 2f) else floatArrayOf(5f, 4f)
            val style = Stroke(spec.mark, pathEffect = if (reading.state == State.LEARNING) PathEffect.dashPathEffect(dash) else null)
            val color = if (spec.isFlat) palette.ink else palette.mark
            drawPath(spec.markPath(f.low, -1), color, style = style)
            drawPath(spec.markPath(f.high, 1), color, style = style)
        }
        if (!spec.isFlat && shine != null) shine(shine)
    }

    private fun DrawScope.inside(f: VialFrame) {
        drawPath(glass, Brush.verticalGradient(*palette.liquid.toTypedArray(), startY = r.top, endY = r.bottom))
        drawPath(spec.outside(f.low, -1), palette.veil)
        drawPath(spec.outside(f.high, 1), palette.veil)
        if (spec.isFlat) return

        val clear = palette.endShade.copy(alpha = 0f)
        drawRect(
            Brush.horizontalGradient(
                0f to palette.endShade, 0.05f to clear, 0.95f to clear, 1f to palette.endShade, startX = r.left, endX = r.right,
            ),
            Offset(r.left, r.top - 4), Size(r.width, r.height + 8),
        )
        val soft = r.height * 0.03f
        softEllipse(Offset(r.center.x, r.top + r.height * 0.83f), r.width * 0.47f, r.height * 0.03f, soft, palette.caustic)
        if (!reading.hasBubble) return
        softEllipse(Offset(f.light, spec.bubbleY + r.height * 0.36f), spec.bubble.width * 0.46f, r.height * 0.075f, soft, palette.caustic)
        softEllipse(
            Offset(f.bubble, spec.bubbleY + spec.bubble.height * 0.18f),
            spec.bubble.width * 0.56f * (1 + f.stretch), spec.bubble.height * 0.52f, soft, palette.bubbleShade,
        )
    }

    private fun DrawScope.bubble(f: VialFrame) {
        val size = Size(spec.bubble.width * (1 + f.stretch), spec.bubble.height * (1 - f.stretch * 0.45f))
        val center = Offset(f.bubble, spec.bubbleY)
        val shape = bubblePath(center, size)
        if (spec.isFlat) {
            drawPath(shape, palette.air)
            drawPath(shape, palette.rim, style = Stroke(1.4f))
            return
        }
        val a = size.width / 2
        val b = size.height / 2
        val line = (spec.bubble.height * 0.05f).coerceIn(1.2f, 1.6f)
        drawPath(
            shape,
            Brush.verticalGradient(
                0f to palette.airTop, 0.55f to palette.airMiddle, 1f to palette.airBottom, startY = center.y - b, endY = center.y + b,
            ),
        )
        drawPath(
            shape, Brush.verticalGradient(listOf(palette.rim, palette.rim.copy(alpha = 0.62f)), center.y - b, center.y + b),
            style = Stroke(line),
        )
        // Light caught on the lower wall, and one small reflection.
        fun x(t: Float) = center.x + t * a
        fun y(t: Float) = center.y + t * b
        val lower = Path().apply {
            moveTo(x(-0.86f), y(0.16f))
            cubicTo(x(-0.84f), y(0.62f), x(-0.5f), y(0.86f), x(0f), y(0.86f))
            cubicTo(x(0.5f), y(0.86f), x(0.84f), y(0.62f), x(0.86f), y(0.16f))
        }
        drawPath(lower, Color.White, style = Stroke(line * 0.9f, cap = StrokeCap.Round))
        val spark = Path().apply {
            moveTo(x(-0.66f), y(-0.30f))
            quadraticTo(x(-0.60f), y(-0.60f), x(-0.22f), y(-0.64f))
        }
        drawPath(spark, Color.White, style = Stroke(b * 0.15f, cap = StrokeCap.Round))
    }

    /** One thin reflection along the glass. The only part that answers to tilting the phone. */
    fun DrawScope.shine(offset: Float) {
        val y = r.top + r.height * 0.12f
        val path = Path().apply {
            moveTo(r.left + spec.corner, y + spec.bow * 0.6f)
            quadraticTo(r.center.x, y - spec.bow * 1.2f, r.right - spec.corner, y + spec.bow * 0.6f)
        }
        fun at(alpha: Float) = palette.shine.copy(alpha = palette.shine.alpha * alpha)
        drawPath(
            path,
            Brush.horizontalGradient(
                0f to at(0f), 0.08f to at(1f), 0.55f to at(0.75f), 0.64f to at(0.25f), 0.72f to at(0.9f), 0.95f to at(0f), 1f to at(0f),
                startX = r.left + offset, endX = r.right + offset,
            ),
            style = Stroke(r.height * 0.032f, cap = StrokeCap.Round),
        )
    }
}

/** Lines under the glass; every tenth unit is longer, a typical day the longest. */
fun DrawScope.graduations(spec: VialSpec, scale: BalanceScale, palette: Palette, y: Float, step: Int, hero: Boolean = false) {
    fun line(x: Float, length: Float, width: Float, color: Color) = drawRect(color, Offset(x - width / 2, y), Size(width, length))
    for (load in 0..100 step step) {
        val isMajor = load % 10 == 0
        val length = if (hero) (if (isMajor) 9f else 5f) else (if (isMajor) 4.5f else 3f)
        val color = if (isMajor) palette.tick else palette.tick.copy(alpha = 0.75f)
        line(spec.x(scale.position(load.toDouble())), length, if (isMajor) 1.25f else 0.9f, color)
    }
    line(spec.x(scale.position(scale.typical)), if (hero) 16f else 7.5f, if (hero) 2.4f else 2f, palette.ink)
}

/** The groove the vial lies in. The only depth in the app. */
fun DrawScope.groove(palette: Palette, top: Float, height: Float, width: Float) {
    val bottom = top + height
    drawRect(Brush.verticalGradient(listOf(palette.recess, palette.recess2), top, bottom), Offset(0f, top), Size(width, height))
    val shade = listOf(palette.shade.copy(alpha = 0.26f), palette.shade.copy(alpha = 0f))
    drawRect(Brush.verticalGradient(shade, top, top + 7), Offset(0f, top), Size(width, 7f))
    drawRect(palette.shade.copy(alpha = 0.42f), Offset(0f, top), Size(width, 1f))
    drawRect(palette.lineHighlight, Offset(0f, bottom), Size(width, 1f))
}

enum class VialSize { MEDIUM, SMALL, ROW }

/** A still vial in one of the smaller sizes: day rows and details. Say what it shows in the text next to it. */
@Composable
fun StaticVial(reading: VialReading, size: VialSize, modifier: Modifier = Modifier, showsScale: Boolean = true) {
    val colors = palette
    val height = when (size) {
        VialSize.MEDIUM -> if (showsScale) 60 else 53
        VialSize.SMALL -> if (showsScale) 60 else 54
        VialSize.ROW -> 22
    }
    Canvas(modifier.fillMaxWidth().height(height.dp)) { inDp { width, _ -> staticVial(reading, size, colors, width, showsScale) } }
}

/**
 * Also draws the vial in widgets, where there is no composition.
 *
 * @param step units of load between two lines of the scale.
 */
fun DrawScope.staticVial(
    reading: VialReading, size: VialSize, palette: Palette, width: Float, showsScale: Boolean = true,
    step: Int = if (size == VialSize.SMALL) 10 else 5,
) {
    val spec = when (size) {
        VialSize.MEDIUM -> VialSpec.medium(width)
        VialSize.SMALL -> VialSpec.small(width)
        VialSize.ROW -> VialSpec.row(width)
    }
    val scale = BalanceScale(reading.typical)
    if (showsScale && size != VialSize.ROW) {
        graduations(spec, scale, palette, spec.rect.bottom + spec.wall + 3.5f, step)
    }
    with(VialDrawing(spec, reading, palette)) { draw(frame(scale)) }
}
