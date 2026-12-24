package com.hussainn7.equilibrium.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** For headers and other tight places: text in here grows with the phone's setting only up to [scale]. */
@Composable
fun LargestText(scale: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val capped = if (density.fontScale > scale) Density(density.density, scale) else density
    CompositionLocalProvider(LocalDensity provides capped, content)
}

/** Text so large that things side by side need lines of their own. */
val isLargeText: Boolean
    @Composable get() = LocalDensity.current.fontScale >= 1.6f
