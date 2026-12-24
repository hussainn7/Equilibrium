package com.hussainn7.equilibrium.ui.design

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import com.hussainn7.equilibrium.core.engine.BalanceEngine
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.VitalReading
import com.hussainn7.equilibrium.core.model.rounded
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Load is not placed in a straight line. The scale is bent so that a typical day always
 * sits in the middle; the bubble, both marks and every graduation use this one function.
 */
data class BalanceScale(val typical: Double) {
    private val gamma = ln(0.5) / ln(typical.coerceIn(20.0, 60.0) / 100)

    /** 0…1 from the left stop to the right stop. */
    fun position(load: Double): Float = (load.coerceIn(0.0, 100.0) / 100).pow(gamma).toFloat()

    /** The load at a place on the scale, for a finger that moves the bubble. */
    fun load(position: Float): Double = 100 * position.coerceIn(0f, 1f).toDouble().pow(1 / gamma)
}

/** What the vial shows. */
data class VialReading(val load: Double?, val low: Double, val high: Double, val typical: Double, val state: State) {
    enum class State {
        KNOWN,

        /** Still learning: dashed marks. */
        LEARNING,

        /** No night, so no range. Never a guess. */
        UNKNOWN,
    }

    val hasBubble: Boolean get() = state != State.UNKNOWN && load != null

    /**
     * "Load 12 so far. Today’s range 40 to 58. A typical day is 36."
     *
     * @param showsNumbers off when scores are hidden: "Load is inside today’s range."
     */
    fun spoken(isToday: Boolean = true, showsNumbers: Boolean = true): String = if (showsNumbers) numbers(isToday) else words(isToday)

    private fun words(isToday: Boolean): String = when {
        state == State.UNKNOWN -> if (isToday) "No range today." else "No range."
        load == null -> "No load yet."
        else -> {
            val place = if (load < low) "below" else if (load > high) "above" else "inside"
            "Load is $place ${if (isToday) "today’s range" else "that day’s range"}."
        }
    }

    private fun numbers(isToday: Boolean): String = listOfNotNull(
        load?.let { "Load ${it.roundToInt()}${if (isToday) " so far" else ""}." },
        when (state) {
            State.UNKNOWN -> if (isToday) "No range today." else "No range."
            State.LEARNING -> "First estimate of your range, ${low.roundToInt()} to ${high.roundToInt()}."
            State.KNOWN -> "${if (isToday) "Today’s range" else "Range"} ${low.roundToInt()} to ${high.roundToInt()}."
        },
        "A typical day is ${typical.roundToInt()}.",
    ).joinToString(" ")

    companion object {
        val Empty = VialReading(null, 0.0, 0.0, BalanceEngine.DEFAULT_TYPICAL_LOAD, State.UNKNOWN)

        /** Whole numbers, as they are written and as the state compares them. So a bubble never contradicts its word. */
        fun of(day: DaySummary): VialReading {
            val measured = with(day.record) { hrSamples.isNotEmpty() || steps != null || workouts.isNotEmpty() }
            return VialReading(
                load = day.load.score.takeIf { measured || it > 0 }?.rounded(),
                low = day.balance.targetLow.rounded(),
                high = day.balance.targetHigh.rounded(),
                typical = day.balance.typicalLoad ?: BalanceEngine.DEFAULT_TYPICAL_LOAD,
                state = when (day.recovery?.isCalibrating) {
                    null -> State.UNKNOWN
                    true -> State.LEARNING
                    false -> State.KNOWN
                },
            )
        }
    }
}

/** −1…1 inside the usual range, beyond that outside it. */
val VitalReading.deviation: Double?
    get() {
        val value = value ?: return null
        val low = low ?: return null
        val high = high ?: return null
        return if (high > low) (value - (low + high) / 2) / ((high - low) / 2) else null
    }

/** Measures of the vial at one size, in dp. Only the width stretches. */
data class VialSpec(
    /** The vial inside its frame. */
    val rect: Rect,
    val bow: Float,
    val corner: Float,
    val bubble: Size,
    val wall: Float,
    val mark: Float,
    /** Small flat drawing for rows and tables. */
    val isFlat: Boolean = false,
) {
    /** A bubble at 0 or 100 rests just inside the glass. */
    fun x(position: Float): Float {
        val inset = bubble.width / 2 + if (isFlat) 2 else 5
        return rect.left + inset + position * (rect.width - 2 * inset)
    }

    val bubbleY: Float get() = rect.top + rect.height * 0.46f

    /** A barrel with square shoulders. */
    fun glass(outset: Float = 0f): Path {
        val left = rect.left - outset * 0.6f
        val right = rect.right + outset * 0.6f
        val c = corner + outset * 0.6f
        val top = rect.top - outset + bow
        val bottom = rect.bottom + outset - bow
        val middle = rect.center.x
        return Path().apply {
            moveTo(left + c, top)
            quadraticTo(middle, top - 2 * bow, right - c, top)
            quadraticTo(right, top, right, top + c)
            lineTo(right, bottom - c)
            quadraticTo(right, bottom, right - c, bottom)
            quadraticTo(middle, bottom + 2 * bow, left + c, bottom)
            quadraticTo(left, bottom, left, bottom - c)
            lineTo(left, top + c)
            quadraticTo(left, top, left + c, top)
            close()
        }
    }

    /** How far the marks reach over the glass. */
    val overhang: Float get() = if (isFlat) 2.5f else wall + 1

    /** Marks lie on a round tube, so they bow outwards. */
    val markBow: Float get() = if (isFlat) 0f else rect.height * 0.05f

    /** @param side −1 for the lower mark, 1 for the upper one. */
    fun markPath(x: Float, side: Int): Path {
        val top = rect.top - overhang
        val bottom = rect.bottom + overhang
        return Path().apply {
            moveTo(x, top)
            quadraticTo(x + side * markBow * 2, (top + bottom) / 2, x, bottom)
        }
    }

    /** Everything on the outer side of a mark. */
    fun outside(x: Float, side: Int): Path = markPath(x, side).apply {
        val edge = if (side < 0) rect.left - 6 else rect.right + 6
        lineTo(edge, rect.bottom + overhang)
        lineTo(edge, rect.top - overhang)
        close()
    }

    companion object {
        fun hero(width: Float): VialSpec {
            // On wide screens the vial stops growing and stays in the middle.
            val w = (width - 24).coerceAtMost(460f)
            return VialSpec(Rect(Offset((width - w) / 2, 50f), Size(w, 72f)), 5f, 13f, Size(42f, 29f), 4f, 2.4f)
        }

        fun medium(width: Float) =
            VialSpec(Rect(Offset(3f, 5f), Size(width - 6, 42f)), 3f, 9f, Size(32f, 20f), 2.5f, 2f)

        fun small(width: Float) =
            VialSpec(Rect(Offset(2f, 4f), Size(width - 4, 45f)), 2.6f, 9f, Size(17f, 14f), 2f, 1.8f)

        fun row(width: Float) =
            VialSpec(Rect(Offset(1f, 3f), Size(width - 2, 16f)), 1f, 5f, Size(12f, 9f), 0f, 1.6f, isFlat = true)
    }
}

/** A squeezed circle, like an air bubble in a tube. Not a pill. */
fun bubblePath(center: Offset, size: Size): Path {
    val a = size.width / 2
    val b = size.height / 2
    val k = 0.6f * a
    val m = 0.8f * b
    val (x, y) = center
    return Path().apply {
        moveTo(x - a, y)
        cubicTo(x - a, y - m, x - k, y - b, x, y - b)
        cubicTo(x + k, y - b, x + a, y - m, x + a, y)
        cubicTo(x + a, y + m, x + k, y + b, x, y + b)
        cubicTo(x - k, y + b, x - a, y + m, x - a, y)
        close()
    }
}
