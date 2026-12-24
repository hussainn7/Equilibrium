package com.hussainn7.equilibrium.ui.design

import android.view.View
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat

/** Something was picked: a day, a chip. */
fun View.tick() {
    ViewCompat.performHapticFeedback(this, HapticFeedbackConstantsCompat.SEGMENT_TICK)
}

/** One of many in a row, while a finger moves along a chart. */
fun View.lightTick() {
    ViewCompat.performHapticFeedback(this, HapticFeedbackConstantsCompat.SEGMENT_FREQUENT_TICK)
}
