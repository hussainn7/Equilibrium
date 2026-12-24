package com.hussainn7.equilibrium.ui.notes

import com.hussainn7.equilibrium.core.engine.FactorEffect
import com.hussainn7.equilibrium.core.engine.JournalEngine
import com.hussainn7.equilibrium.core.engine.Words
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.JournalEntry
import com.hussainn7.equilibrium.core.model.JournalFactor
import com.hussainn7.equilibrium.ui.shell.AppState
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * What the notes say so far.
 *
 * @param effects the clearest difference first, whichever way it points.
 * @param nights noted ones that have a recovery to compare.
 */
internal class Findings(
    val effects: List<FactorEffect>,
    val waiting: List<Waiting>,
    val nights: Int,
    val usual: ClosedFloatingPointRange<Double>?,
) {
    /** Noted, but not yet often enough with and without it. */
    data class Waiting(val factor: JournalFactor, val with: Int, val without: Int)

    companion object {
        fun of(app: AppState): Findings {
            val counted = app.journal.values.filter { app.summary(it.date)?.recovery != null }
            return Findings(
                app.factorEffects.sortedByDescending { abs(it.delta) }, waiting(counted, app.factorEffects.map { it.factor }.toSet()),
                counted.size, app.usual(DayKey.addDays(app.today, 1)) { it.recovery?.score?.toDouble() },
            )
        }

        /** Counts by the same rule as [JournalEngine]: only answered days, and a day without a factor is one without it. */
        fun waiting(counted: List<JournalEntry>, done: Set<JournalFactor>): List<Waiting> =
            JournalFactor.entries.filter { it !in done }.mapNotNull { factor ->
                val with = counted.count { factor in it.factors }
                Waiting(factor, with, counted.size - with).takeIf { with > 0 }
            }
    }
}

/** "Two more nights with it and one without it until this can be compared". */
internal val Findings.Waiting.words: String
    get() {
        val missingWith = (JournalEngine.MINIMUM_DAYS - with).coerceAtLeast(0)
        val missingWithout = (JournalEngine.MINIMUM_DAYS - without).coerceAtLeast(0)
        fun more(count: Int) = "${Words.number(count)} more ${if (count == 1) "night" else "nights"}"
        val need = when {
            missingWith > 0 && missingWithout > 0 -> "${more(missingWith)} with it and ${Words.number(missingWithout)} without it"
            missingWith > 0 -> more(missingWith)
            else -> "${more(missingWithout)} without it"
        }
        return need.replaceFirstChar(Char::uppercaseChar) + " until this can be compared"
    }

/** "12 points lower, 8 nights". Differences below three points are noise. */
internal fun differenceWords(effect: FactorEffect, showsScores: Boolean): String {
    val points = effect.delta.roundToInt()
    val nights = "${effect.daysWith} nights"
    if (abs(points) < 3) return "no clear difference, $nights"
    val direction = if (points < 0) "lower" else "higher"
    return if (showsScores) "${abs(points)} points $direction, $nights" else "$direction, $nights"
}
