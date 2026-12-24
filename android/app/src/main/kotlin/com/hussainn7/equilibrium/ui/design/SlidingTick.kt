package com.hussainn7.equilibrium.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import kotlin.math.floor

/** Where a few choices lie next to each other, so that a tick can slide from one to another. */
@Stable
class Centers internal constructor(count: Int) {
    private val places = mutableStateListOf<Float>().apply { repeat(count) { add(Float.NaN) } }

    operator fun set(index: Int, center: Float) {
        places[index] = center
    }

    /** Between two choices when [position] isn't whole. Null before they are laid out. */
    fun at(position: Float): Float? {
        val low = floor(position).toInt().coerceIn(places.indices)
        val from = places[low]
        val to = places[(low + 1).coerceAtMost(places.lastIndex)]
        return (from + (to - from) * (position - low)).takeUnless { it.isNaN() }
    }
}

@Composable
fun rememberCenters(count: Int): Centers = remember(count) { Centers(count) }
