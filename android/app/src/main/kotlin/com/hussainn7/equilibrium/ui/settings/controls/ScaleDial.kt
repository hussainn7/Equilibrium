package com.hussainn7.equilibrium.ui.settings.controls

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.spring
import androidx.compose.animation.splineBasedDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hussainn7.equilibrium.ui.design.fixedStyle
import com.hussainn7.equilibrium.ui.design.lightTick
import com.hussainn7.equilibrium.ui.design.palette
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** The numbers on a dial. */
data class DialScale(
    val range: IntRange,
    /** Distance between two lines. */
    val step: Int = 1,
    /** Every so many units a line is long and carries its number. */
    val major: Int = 10,
    val label: (Int) -> String = { "$it" },
) {
    val last: Int get() = (range.last - range.first) / step

    fun value(index: Int): Int = range.first + index.coerceIn(0, last) * step

    fun index(value: Int): Int = ((value - range.first).toFloat() / step).roundToInt().coerceIn(0, last)
}

/**
 * Sets a number by sliding a graduated scale under a fixed mark, like the drum of an
 * instrument. Runs from edge to edge.
 *
 * @param spoken the value as TalkBack says it.
 */
@Composable
fun ScaleDial(name: String, value: Int, onChange: (Int) -> Unit, scale: DialScale, modifier: Modifier = Modifier, spoken: (Int) -> String) {
    val colors = palette
    val view = LocalView.current
    val density = LocalDensity.current
    val change by rememberUpdatedState(onChange)
    val current by rememberUpdatedState(value)

    /** The line under the mark; between two of them while the scale moves. Read only while drawing. */
    var at by remember(scale.range) { mutableFloatStateOf(scale.index(value).toFloat()) }
    val pitch = with(density) { PITCH.dp.toPx() }
    val scope = rememberCoroutineScope()
    var motion by remember { mutableStateOf<Job?>(null) }
    val drag = rememberDraggableState { at = (at - it / pitch).coerceIn(0f, scale.last.toFloat()) }

    fun settle(target: Int, velocity: Float = 0f) {
        motion?.cancel()
        motion = scope.launch {
            animate(at, target.coerceIn(0, scale.last).toFloat(), velocity, spring(stiffness = 220f, dampingRatio = 1f)) { now, _ -> at = now }
        }
    }

    LaunchedEffect(scale.range) {
        snapshotFlow { at.roundToInt() }.drop(1).collect { index ->
            if (index == scale.index(current)) return@collect
            view.lightTick()
            change(scale.value(index))
        }
    }
    // The value can also change elsewhere, such as from "My own" back to "From my age".
    LaunchedEffect(value, scale.range) { if (scale.index(value) != at.roundToInt()) settle(scale.index(value)) }

    val textScale = density.fontScale.coerceAtMost(1.8f)
    val measurer = rememberTextMeasurer()
    val labels = remember(scale.range, textScale, colors) {
        (scale.range.first..scale.range.last).filter { it % scale.major == 0 }.associateWith {
            measurer.measure(scale.label(it), fixedStyle(13.sp, color = colors.ink2), density = Density(density.density, textScale))
        }
    }
    Canvas(
        modifier.fillMaxWidth().height((36 + 20 * textScale).dp)
            .pointerInput(scale.range) {
                detectTapGestures { settle((at + (it.x - size.width / 2f) / pitch).roundToInt()) }
            }
            .draggable(
                drag, Orientation.Horizontal,
                startDragImmediately = motion?.isActive == true,
                onDragStarted = { motion?.cancel() },
                onDragStopped = { velocity ->
                    val way = splineBasedDecay<Float>(density).calculateTargetValue(0f, velocity)
                    settle((at - way / pitch).roundToInt(), -velocity / pitch)
                },
            )
            .semantics {
                contentDescription = name
                stateDescription = spoken(value)
                progressBarRangeInfo = ProgressBarRangeInfo(
                    value.toFloat(), scale.range.first.toFloat()..scale.range.last.toFloat(), steps = scale.last - 1,
                )
                setProgress {
                    settle(scale.index(it.roundToInt()))
                    true
                }
            },
    ) {
        val middle = size.width / 2
        val reach = middle / pitch + 1
        for (index in floor(at - reach).toInt()..ceil(at + reach).toInt()) {
            if (index !in 0..scale.last) continue
            val mark = scale.value(index)
            val x = middle + (index - at) * pitch
            val isMajor = mark % scale.major == 0
            val length = if (isMajor) 22 else if (mark % scale.major == scale.major / 2) 16 else 11
            val width = if (isMajor) 1.6.dp.toPx() else 1.1.dp.toPx()
            drawRect(if (isMajor) colors.ink2 else colors.tick, Offset(x - width / 2, 0f), Size(width, length.dp.toPx()))
            labels[mark]?.let { label: TextLayoutResult -> drawText(label, topLeft = Offset(x - label.size.width / 2, 28.dp.toPx())) }
        }
        val width = 2.4.dp.toPx()
        drawRect(colors.ink, Offset(middle - width / 2, 0f), Size(width, 30.dp.toPx()))
    }
}

/** Distance between two lines in dp. */
private const val PITCH = 11
