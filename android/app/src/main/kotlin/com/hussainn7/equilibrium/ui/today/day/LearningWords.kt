package com.hussainn7.equilibrium.ui.today.day

import com.hussainn7.equilibrium.core.engine.BalanceState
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

/** The words under Load. "Typical" above them already compares with the usual, so hidden scores leave only the range to name. */
internal fun DaySummary.loadWord(isToday: Boolean, hidesScores: Boolean): String = when {
    isLearning -> if (isToday) "so far" else "learning"
    hidesScores && !isToday && balance.state == BalanceState.ROOM -> "under range"
    hidesScores && !isToday && balance.state == BalanceState.UNKNOWN -> "no range"
    else -> Words.load(balance, isToday)
}

/** "Over on 3 of 6 days", from the days whose range has settled. */
internal fun List<DaySummary>.rangeSummary(today: String): String {
    val settled = filterNot { it.isLearning }
    return if (settled.isEmpty() && isNotEmpty()) "Learning your usual" else Words.week(settled, today)
}
