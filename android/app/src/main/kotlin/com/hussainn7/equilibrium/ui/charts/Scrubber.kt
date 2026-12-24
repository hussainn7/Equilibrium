package com.hussainn7.equilibrium.ui.charts

import android.view.View
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat
import kotlin.math.abs

private const val HOLD_MILLIS = 180L

/**
 * Follows a finger along a chart: hold, or move sideways. Moving up or down still scrolls
 * the page.
 *
 * @param target what is under a point, in dp from the left of a chart that is so wide:
 * anything that changes when the finger reaches the next thing. Each change is a light tick.
 * @param onChange the finger's position in dp, or null once it has gone.
 */
@Composable
fun Modifier.scrub(target: (x: Float, width: Float) -> Int, onChange: (x: Float?, width: Float) -> Unit): Modifier {
    val view = LocalView.current
    val currentTarget by rememberUpdatedState(target)
    val currentOnChange by rememberUpdatedState(onChange)
    return pointerInput(view) {
        awaitEachGesture {
            val down = awaitFirstDown()
            var finger = awaitScrub(down) ?: return@awaitEachGesture
            val width = size.width / density
            var last: Int? = null
            try {
                while (finger.pressed) {
                    finger.consume()
                    val x = finger.position.x / density
                    val next = currentTarget(x, width)
                    if (next != last) view.tick()
                    last = next
                    currentOnChange(x, width)
                    finger = awaitChange(down.id) ?: break
                }
                finger.consume()
            } finally {
                currentOnChange(null, width)
            }
        }
    }
}

/** Waits until the finger has rested or moved sideways. Null when it left or scrolls. */
private suspend fun AwaitPointerEventScope.awaitScrub(down: PointerInputChange): PointerInputChange? {
    var latest: PointerInputChange? = down
    withTimeoutOrNull(HOLD_MILLIS) {
        while (true) {
            latest = awaitChange(down.id)?.takeIf { it.pressed && !it.isConsumed }
            val way = (latest ?: break).position - down.position
            if (abs(way.x) > viewConfiguration.touchSlop && abs(way.x) > abs(way.y)) break
            if (abs(way.y) > viewConfiguration.touchSlop) {
                latest = null
                break
            }
        }
    }
    return latest
}

private suspend fun AwaitPointerEventScope.awaitChange(id: PointerId): PointerInputChange? =
    awaitPointerEvent().changes.firstOrNull { it.id == id }

private fun View.tick() {
    ViewCompat.performHapticFeedback(this, HapticFeedbackConstantsCompat.SEGMENT_FREQUENT_TICK)
}
