package com.hussainn7.equilibrium.ui.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalContext
import com.hussainn7.equilibrium.ui.design.reducesMotion

/** How far the lines of a chart have grown from their baseline. */
@Stable
class Growth internal constructor(hasGrown: Boolean) {
    private val animation = Animatable(if (hasGrown) 1f else 0f)
    internal var isSeen by mutableStateOf(hasGrown)

    /** 0…1. Read it only while drawing. */
    val value: Float get() = animation.value

    internal suspend fun run() {
        animation.animateTo(1f, tween(360, easing = LinearOutSlowInEasing))
    }
}

/**
 * Lets a chart grow in the first time it is looked at. It doesn't do it again after a visit
 * to another tab or screen, and doesn't move at all when animations are removed.
 */
@Composable
fun rememberGrowth(): Growth {
    val context = LocalContext.current
    var hasGrown by rememberSaveable { mutableStateOf(context.reducesMotion()) }
    val growth = remember { Growth(hasGrown) }
    if (growth.isSeen) {
        LaunchedEffect(growth) {
            hasGrown = true
            growth.run()
        }
    }
    return growth
}

/** Goes on the chart whose lines read [growth]. */
fun Modifier.growsIn(growth: Growth): Modifier =
    if (growth.isSeen) this else onVisibilityChanged(minFractionVisible = 0.35f) { if (it) growth.isSeen = true }
