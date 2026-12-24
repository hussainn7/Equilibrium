package com.hussainn7.equilibrium.ui.shell

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.EngravedRule

/** The edge content disappears under. Shows once the page has moved. */
@Composable
fun HeaderRule(scroll: ScrollState, modifier: Modifier = Modifier) {
    val slack = with(LocalDensity.current) { 4.dp.toPx() }
    val isScrolled by remember(scroll, slack) { derivedStateOf { scroll.value > slack } }
    HeaderRule(isScrolled, modifier)
}

@Composable
fun HeaderRule(isScrolled: Boolean, modifier: Modifier = Modifier) {
    val shown = animateFloatAsState(if (isScrolled) 1f else 0f, tween(200), label = "rule")
    EngravedRule(modifier.graphicsLayer { alpha = shown.value })
}
