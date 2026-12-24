package com.hussainn7.equilibrium.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout

/**
 * Shows the first arrangement that fits the width without breaking a line, or the last one
 * when none does. For things that stand side by side until the text is large.
 *
 * Each arrangement is one element.
 */
@Composable
fun ThatFits(vararg arrangements: @Composable () -> Unit, modifier: Modifier = Modifier) {
    Layout(contents = arrangements.toList(), modifier) { groups, constraints ->
        val options = groups.map { it.single() }
        val fitting = options.firstOrNull { it.maxIntrinsicWidth(constraints.maxHeight) <= constraints.maxWidth } ?: options.last()
        val placeable = fitting.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}
