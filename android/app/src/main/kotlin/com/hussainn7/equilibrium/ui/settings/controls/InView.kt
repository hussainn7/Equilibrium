package com.hussainn7.equilibrium.ui.settings.controls

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** Keeps all of this above the keyboard while something in it is being typed, not only the line itself. */
@Composable
fun Modifier.aboveKeyboard(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    var isTyping by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(isTyping, keyboard, density) {
        if (!isTyping) return@LaunchedEffect
        val room = with(density) { 12.dp.toPx() }
        snapshotFlow { keyboard.getBottom(density) to size }.collectLatest { (height, size) ->
            if (height > 0) requester.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + room))
        }
    }
    return bringIntoViewRequester(requester).onSizeChanged { size = it }.onFocusChanged { isTyping = it.hasFocus }
}

/** Scrolls to what has just opened, which may lie below the edge of the screen. */
@Composable
fun Modifier.inViewOnceOpen(isOpen: Boolean): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var wasOpen by remember { mutableStateOf(isOpen) }
    LaunchedEffect(isOpen) {
        if (isOpen && !wasOpen) {
            delay(OPENING)
            requester.bringIntoView()
        }
        wasOpen = isOpen
    }
    return bringIntoViewRequester(requester)
}

/** How long something takes to open, in milliseconds. */
internal const val OPENING = 250L
