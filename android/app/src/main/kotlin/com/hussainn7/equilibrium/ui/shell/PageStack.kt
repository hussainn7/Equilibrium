package com.hussainn7.equilibrium.ui.shell

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.hussainn7.equilibrium.ui.design.reducesMotion

/**
 * Screens that slide over each other and follow Android's back gesture. Whatever is shown in
 * here finds [navigator] in [LocalNavigator], so a sheet can have a stack of its own.
 */
@Composable
fun PageStack(navigator: Navigator, modifier: Modifier = Modifier, entries: EntryProviderScope<Route>.() -> Unit) {
    val context = LocalContext.current
    val isStill = remember(context) { context.reducesMotion() }
    CompositionLocalProvider(LocalNavigator provides navigator) {
        NavDisplay(
            backStack = navigator.stack,
            modifier = modifier,
            onBack = { navigator.back() },
            transitionSpec = { if (isStill) cut else open() },
            popTransitionSpec = { if (isStill) cut else close() },
            predictivePopTransitionSpec = { if (isStill) cut else close() },
            entryProvider = entryProvider(builder = entries),
        )
    }
}

/** With durations of nothing, a slide would still show its first picture. */
private val cut = EnterTransition.None togetherWith ExitTransition.None

private fun open() =
    slideInHorizontally(tween(260)) { it } togetherWith slideOutHorizontally(tween(260)) { -it / 4 } + fadeOut(tween(260))

private fun close() =
    slideInHorizontally(tween(260)) { -it / 4 } + fadeIn(tween(260)) togetherWith slideOutHorizontally(tween(260)) { it }
