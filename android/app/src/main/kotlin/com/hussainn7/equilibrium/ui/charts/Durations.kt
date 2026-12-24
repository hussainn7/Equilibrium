package com.hussainn7.equilibrium.ui.charts

import kotlin.math.roundToInt

/** "1 h 42" or "18 min", for tables. */
val Double.shortDuration: String
    get() {
        val total = roundToInt()
        return if (total < 60) "$total min" else "${total / 60} h ${"${total % 60}".padStart(2, '0')}"
    }
