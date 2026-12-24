package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Swiping sideways turns the words to another day. All measures are in dp. */
@Stable
class DayTurn internal constructor(private val scope: CoroutineScope, private val density: Float) {
    internal var page: DayPage? = null
    internal var onSelect: (String) -> Unit = {}

    private var finger = 0f
    private var shift by mutableFloatStateOf(0f)
    private var isTurning = false
    private var settling: Job? = null

    internal val drag = DraggableState { pixels ->
        if (isTurning) return@DraggableState
        settling?.cancel()
        finger += pixels / density
        // The words give way less when there is no day on that side.
        shift = finger * if (neighbour(finger) != null) 0.5f else 0.12f
    }

    internal fun release(pixelsPerSecond: Float) {
        val by = finger
        val speed = pixelsPerSecond / density
        finger = 0f
        if (isTurning) return
        val isFar = abs(by) > 80 || abs(speed) > 500 && by * speed > 0
        val target = neighbour(by)
        if (isFar && target != null) turn(target) else settling = scope.launch { animate(shift, 0f, animationSpec = tween(200)) { v, _ -> shift = v } }
    }

    private fun neighbour(by: Float): String? = if (by > 0) page?.before else page?.after

    fun turn(day: String) {
        val current = page?.key ?: return
        if (isTurning) return
        isTurning = true
        val side = if (day < current) 1 else -1
        scope.launch {
            try {
                animate(shift, side * AWAY, animationSpec = tween(100, easing = FastOutLinearInEasing)) { v, _ -> shift = v }
                onSelect(day)
                animate(side * -70f, 0f, animationSpec = tween(220, easing = LinearOutSlowInEasing)) { v, _ -> shift = v }
            } finally {
                isTurning = false
            }
        }
    }

    /** For the words that move. */
    val moving: Modifier = Modifier.graphicsLayer {
        translationX = shift * density
        alpha = 1 - (abs(shift) / AWAY).coerceAtMost(1f)
    }

    private companion object {
        const val AWAY = 110f
    }
}

@Composable
fun rememberDayTurn(page: DayPage, onSelect: (String) -> Unit): DayTurn {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    val select by rememberUpdatedState(onSelect)
    val turn = remember(density) { DayTurn(scope, density).apply { this.onSelect = { select(it) } } }
    turn.page = page
    return turn
}

/** Goes on the area that can be swiped. Moving up or down still scrolls the page. */
fun Modifier.turnsDays(turn: DayTurn): Modifier =
    draggable(turn.drag, Orientation.Horizontal, onDragStopped = { turn.release(it) })
