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
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** Keeps all of this above the keyboard while something in it is being typed, not only the line itself. */
@Composable
fun Modifier.aboveKeyboard(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    var isTyping by remember { mutableStateOf(false) }
    LaunchedEffect(isTyping, keyboard, density) {
        if (isTyping) snapshotFlow { keyboard.getBottom(density) }.collectLatest { if (it > 0) requester.bringIntoView() }
    }
    return bringIntoViewRequester(requester).onFocusChanged { isTyping = it.hasFocus }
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
