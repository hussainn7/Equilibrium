package com.hussainn7.equilibrium.ui.design

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.hussainn7.equilibrium.ui.design.VialReading.State
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The vial on Today and on the Balance screen: range label, groove, vial, graduations and
 * the words under them.
 *
 * @param day a new result for this day lets the bubble travel once.
 * @param isStale the data is hours old: the vial steps back.
 * @param showsNumbers off when scores are hidden.
 * @param bubbleWord the word under the bubble, when it isn't "Now".
 * @param onDrag set only in the introduction, where the bubble can be played with. Everywhere else it is data.
 */
@Composable
fun HeroVial(
    reading: VialReading,
    day: String,
    modifier: Modifier = Modifier,
    isToday: Boolean = true,
    isStale: Boolean = false,
    showsNumbers: Boolean = true,
    bubbleWord: String? = null,
    onDrag: ((Double) -> Unit)? = null,
) {
    val colors = palette
    val density = LocalDensity.current
    // Text in the drawing stops growing at 1.4×; the verdict above it never does.
    val textScale = density.fontScale.coerceAtMost(1.4f)
    val top = 15 * (textScale - 1) * 1.2f
    val height = 180 + top + 13 * (textScale - 1) * 1.4f
    val measurer = rememberTextMeasurer()
    val words = remember(reading, isToday, showsNumbers, bubbleWord, colors, density) {
        HeroWords(measurer, Density(density.density, textScale), reading, isToday, showsNumbers, bubbleWord, colors)
    }
    val settle = rememberSettle(reading, day, isToday)
    var isOnScreen by remember { mutableStateOf(false) }
    val tilt = rememberTilt(isOnScreen)

    Box(
        modifier.fillMaxWidth().height(height.dp).onVisibilityChanged(minFractionVisible = 0.3f) { isOnScreen = it }
            .then(if (onDrag == null) Modifier else Modifier.movesBubble(reading, day, settle, onDrag))
            .clearAndSetSemantics {
                contentDescription = "Balance. ${reading.spoken(isToday, showsNumbers)}"
                if (onDrag != null) {
                    progressBarRangeInfo = ProgressBarRangeInfo((reading.load ?: 0.0).toFloat(), 0f..100f, steps = 9)
                    setProgress {
                        onDrag(it.toDouble())
                        true
                    }
                }
            },
    ) {
        Canvas(Modifier.matchParentSize()) {
            // The groove runs from edge to edge, also where the page is narrower than the screen.
            inDp { width, _ -> translate(-width, top) { groove(colors, 36f, 100f, width * 3) } }
        }
        Canvas(Modifier.matchParentSize()) {
            inDp { width, _ ->
                translate(top = top) {
                    val spec = VialSpec.hero(width)
                    val scale = BalanceScale(reading.typical)
                    graduations(spec, scale, colors, GROOVE_BOTTOM + 5, step = 2, hero = true)
                    val frame = settle.frame(spec, scale, VialDrawing(spec, reading, colors).frame(scale))
                    words.draw(this, spec, scale, width, frame)
                }
            }
        }
        Canvas(Modifier.matchParentSize().graphicsLayer { alpha = if (isStale) 0.6f else 1f }) {
            inDp { width, _ ->
                translate(top = top) {
                    val spec = VialSpec.hero(width)
                    val scale = BalanceScale(reading.typical)
                    with(VialDrawing(spec, reading, colors)) { draw(settle.frame(spec, scale, frame(scale)), shine = null) }
                }
            }
        }
        Canvas(Modifier.matchParentSize().graphicsLayer { alpha = if (isStale) 0.6f else 1f }) {
            inDp { width, _ ->
                translate(top = top) { with(VialDrawing(VialSpec.hero(width), reading, colors)) { shine(tilt.floatValue) } }
            }
        }
    }
}

private const val GROOVE_BOTTOM = 136f

/** The range label with its bracket, the pointer, and the words on the axis. */
private class HeroWords(
    measurer: TextMeasurer,
    private val words: Density,
    private val reading: VialReading,
    isToday: Boolean,
    showsNumbers: Boolean,
    bubbleWord: String?,
    private val palette: Palette,
) {
    private fun TextMeasurer.word(text: String, color: Color, weight: Int = 500): TextLayoutResult =
        measure(text, fixedStyle(13.sp, weight, color), density = words, maxLines = 1)

    private val hasNow = reading.hasBubble
    private val typical = measurer.word("Typical day", palette.ink2)
    private val light = measurer.word("Light", palette.ink2)
    private val hard = measurer.word("Hard", palette.ink2)
    private val now = measurer.word(bubbleWord ?: if (isToday) "Now" else "Load", palette.steel, 650)
    private val range = measurer.measure(
        buildAnnotatedString {
            append(
                when (reading.state) {
                    State.UNKNOWN -> if (isToday) "No range today" else "No range that day"
                    State.LEARNING -> "First estimate"
                    State.KNOWN -> if (isToday) "Today’s range" else "That day’s range"
                },
            )
            if (reading.state != State.UNKNOWN && showsNumbers) {
                withStyle(SpanStyle(palette.ink, fontWeight = FontWeight(650))) {
                    append(" ${reading.low.roundToInt()}–${reading.high.roundToInt()}")
                }
            }
        },
        fixedStyle(15.sp, 500, palette.ink2), density = words, maxLines = 1,
    )

    private val TextLayoutResult.width get() = size.width / words.density
    private val TextLayoutResult.height get() = size.height / words.density

    /** Text is measured in pixels, the drawing is in dp. */
    private fun DrawScope.text(layout: TextLayoutResult, left: Float, middle: Float) {
        scale(1 / words.density, Offset(left, middle - layout.height / 2)) {
            drawText(layout, topLeft = Offset(left, middle - layout.height / 2))
        }
    }

    fun draw(scope: DrawScope, spec: VialSpec, scale: BalanceScale, width: Float, f: VialFrame) = with(scope) {
        val typicalAt = spec.x(scale.position(scale.typical))
        val middle = if (reading.state == State.UNKNOWN) typicalAt else (f.low + f.high) / 2
        val half = range.width / 2
        text(range, middle.coerceIn(20 + half, (width - 20 - half).coerceAtLeast(20 + half)) - half, 20 - range.height / 2)
        if (reading.state != State.UNKNOWN) {
            val foot = spec.rect.top - spec.wall
            val bracket = Path().apply {
                moveTo(f.low, foot)
                lineTo(f.low, 25f)
                lineTo(f.high, 25f)
                lineTo(f.high, foot)
            }
            drawPath(bracket, palette.ink, style = Stroke(1.4f))
        }

        // Now comes first, then Typical day, then Light and Hard.
        val left = spec.rect.left + 12
        val right = spec.rect.right - 12
        val y = GROOVE_BOTTOM + 34
        var typicalX = typicalAt
        if (hasNow && abs(f.bubble - typicalX) < (now.width + typical.width) / 2 + 14) {
            typicalX = if (f.bubble > typicalX) {
                minOf(typicalX, f.bubble - now.width / 2 - 12 - typical.width / 2)
            } else {
                maxOf(typicalX, f.bubble + now.width / 2 + 12 + typical.width / 2)
            }
        }
        val nowX = f.bubble.coerceIn(left + now.width / 2 - 8, right - now.width / 2 + 8)
        val taken = buildList {
            add(typicalX - typical.width / 2..typicalX + typical.width / 2)
            if (hasNow) add(nowX - now.width / 2..nowX + now.width / 2)
        }
        fun isFree(from: Float, to: Float) = taken.all { to + 10 < it.start || from - 10 > it.endInclusive }

        text(typical, typicalX - typical.width / 2, y)
        if (isFree(left, left + light.width)) text(light, left, y)
        if (isFree(right - hard.width, right)) text(hard, right - hard.width, y)
        if (hasNow) {
            val pointer = Path().apply {
                moveTo(f.bubble, 137f)
                lineTo(f.bubble + 5.5f, 147f)
                lineTo(f.bubble - 5.5f, 147f)
                close()
            }
            drawPath(pointer, palette.steel)
            text(now, nowX - now.width / 2, y)
        }
    }
}

// Motion

/** The marks open from a typical day to the range while the bubble travels to its place. */
private class Settle {
    /** Seconds since the start; past the end when everything is at rest. Read only while drawing. */
    val time = mutableFloatStateOf(REST)

    // Where everything comes from, 0…1 on the scale.
    var low by mutableFloatStateOf(0f)
    var high by mutableFloatStateOf(0f)
    var bubble by mutableFloatStateOf(0f)

    fun frame(spec: VialSpec, scale: BalanceScale, target: VialFrame): VialFrame {
        val t = time.floatValue
        if (t >= REST) return target
        val open = 1 - (1 - (t / 0.42f).coerceIn(0f, 1f)).pow(3.2f)
        val from = spec.x(bubble)
        val way = target.bubble - from
        val speed = (spring(t - 0.13f) - spring(t - 0.15f)) / 0.02f
        return VialFrame(
            low = spec.x(low).let { it + (target.low - it) * open },
            high = spec.x(high).let { it + (target.high - it) * open },
            bubble = from + way * spring(t - 0.14f),
            light = from + way * spring(t - 0.156f),
            stretch = (abs(speed * way) / 5200).coerceAtMost(0.2f),
        )
    }

    /** Response 0.62, damping 0.68: one small overshoot, like an air bubble in spirit. */
    private fun spring(t: Float): Float {
        if (t <= 0) return 0f
        val w = 2 * PI / 0.62
        val z = 0.68
        val d = w * sqrt(1 - z * z)
        return (1 - exp(-z * w * t) * (cos(d * t) + z * w / d * sin(d * t))).toFloat()
    }

    companion object {
        const val REST = 0.95f

        /** What the vial showed last, so that coming back to the screen moves nothing. */
        var last: Pair<String, VialReading>? = null
    }
}

/** Runs once per new result. Not on every visit, not while scrolling. */
@Composable
private fun rememberSettle(reading: VialReading, day: String, isToday: Boolean): Settle {
    val settle = remember { Settle() }
    val view = LocalView.current
    val context = LocalContext.current
    val isNew = reading.state != State.UNKNOWN && Settle.last != day to reading
    // Set before the first frame, so the result is not shown before it settles.
    var pending by remember(reading, day) { mutableStateOf(isNew && !context.reducesMotion()) }
    if (pending && settle.time.floatValue >= Settle.REST) {
        val scale = BalanceScale(reading.typical)
        val previous = Settle.last?.takeIf { it.first == day && it.second.typical == reading.typical }?.second
        settle.low = scale.position(previous?.low ?: reading.typical)
        settle.high = scale.position(previous?.high ?: reading.typical)
        settle.bubble = scale.position(previous?.load ?: 0.0)
        settle.time.floatValue = 0f
    }
    LaunchedEffect(reading, day) {
        if (reading.state == State.UNKNOWN) return@LaunchedEffect
        Settle.last = day to reading
        if (!pending) return@LaunchedEffect
        var felt = false
        val start = withFrameNanos { it }
        do {
            val t = withFrameNanos { it - start } / 1e9f
            settle.time.floatValue = t
            if (!felt && t >= 0.45f) {
                felt = true
                // Nothing for too much: the phone doesn't scold.
                if (isToday && reading.load != null && reading.load <= reading.high) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        } while (t < Settle.REST)
        pending = false
    }
    return settle
}

/** The bubble goes along with the finger, without the travel of a new result. Moving up or down still scrolls. */
@Composable
private fun Modifier.movesBubble(reading: VialReading, day: String, settle: Settle, onDrag: (Double) -> Unit): Modifier {
    val current by rememberUpdatedState(reading)
    val move by rememberUpdatedState(onDrag)
    val density = LocalDensity.current.density
    var width by remember { mutableIntStateOf(0) }
    // Where the finger would put the bubble; it may be past the end of the scale.
    var place by remember { mutableFloatStateOf(0f) }
    val state = rememberDraggableState { by ->
        val spec = VialSpec.hero(width / density)
        place += by / density / (spec.x(1f) - spec.x(0f))
        val load = BalanceScale(current.typical).load(place)
        settle.time.floatValue = Settle.REST
        Settle.last = day to current.copy(load = load)
        move(load)
    }
    return onSizeChanged { width = it.width }.draggable(
        state, Orientation.Horizontal, onDragStarted = { place = BalanceScale(current.typical).position(current.load ?: 0.0) },
    )
}

fun Context.reducesMotion(): Boolean = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** Moves only the reflection on the glass. The bubble never follows the tilt. */
@Composable
private fun rememberTilt(isOnScreen: Boolean): FloatState {
    val context = LocalContext.current
    val offset = remember { mutableFloatStateOf(0f) }
    LifecycleResumeEffect(isOnScreen) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY).takeIf { isOnScreen && !context.reducesMotion() }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val next = (event.values[0] / SensorManager.GRAVITY_EARTH * 14).coerceIn(-8f, 8f)
                // Half a dp is the least anyone can see, so a phone on a table redraws nothing.
                if (abs(next - offset.floatValue) > 0.5f) offset.floatValue = next
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        if (sensor != null) sensors.registerListener(listener, sensor, 33_000)
        onPauseOrDispose { sensors.unregisterListener(listener) }
    }
    return offset
}
