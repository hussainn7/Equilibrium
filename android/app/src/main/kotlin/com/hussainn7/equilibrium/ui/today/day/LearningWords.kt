package com.hussainn7.equilibrium.ui.today.day

import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.Words

// The first nights give a range that is only an estimate, so no day is judged by it.

internal val DaySummary.isLearning: Boolean get() = recovery?.isCalibrating == true

/** "In range", "Over", or "Learning" while there is little to compare with. */
internal fun DaySummary.rangeWord(isToday: Boolean): String = when {
    !isLearning -> Words.day(balance.state, isToday)
    isToday -> "So far"
    else -> "Learning"
}

/** The words under Load. */
internal fun DaySummary.loadWord(isToday: Boolean): String = when {
    !isLearning -> Words.load(balance, isToday)
    isToday -> "so far"
    else -> "learning"
}

/** "Over on 3 of 6 days", from the days whose range has settled. */
internal fun List<DaySummary>.rangeSummary(today: String): String {
    val settled = filterNot { it.isLearning }
    return if (settled.isEmpty() && isNotEmpty()) "Learning your usual" else Words.week(settled, today)
}
