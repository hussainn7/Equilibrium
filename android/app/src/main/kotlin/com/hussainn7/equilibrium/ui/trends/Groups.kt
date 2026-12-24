package com.hussainn7.equilibrium.ui.trends

import com.hussainn7.equilibrium.core.engine.Stats
import kotlin.math.abs
import kotlin.math.sqrt

/** Two groups of days next to each other. */
internal class GroupPair private constructor(val first: List<Double>, val second: List<Double>) {
    val average: Double = Stats.mean(first)
    val otherAverage: Double = Stats.mean(second)
    val difference: Double get() = average - otherAverage

    /**
     * True when the gap is clearly larger than what the usual ups and downs would leave
     * between two groups of this size.
     */
    val isClear: Boolean
        get() {
            fun spread(values: List<Double>) = Stats.standardDeviation(values).let { it * it / values.size }
            val noise = sqrt(spread(first) + spread(second))
            return if (noise > 0) abs(difference) / noise >= 2 else abs(difference) > 0
        }

    companion object {
        /** Null unless both groups have enough days to say anything. */
        fun of(first: List<Double>, second: List<Double>, least: Int): GroupPair? =
            if (first.size < least || second.size < least) null else GroupPair(first, second)
    }
}

/** The average of a stretch next to the one before it. */
internal class Change private constructor(val now: Double, val before: Double, val beforeWords: String) {
    val difference: Double get() = now - before

    companion object {
        /** Null while either stretch has too few values. */
        fun of(period: TrendPeriod, history: TrendHistory, value: (TrendDay) -> Double?): Change? {
            fun change(recent: Int, earlier: Int, leastRecent: Int, leastEarlier: Int, words: String): Change? {
                val new = history.last(recent).mapNotNull(value)
                val old = history.before(recent, earlier).mapNotNull(value)
                if (new.size < leastRecent || old.size < leastEarlier) return null
                return Change(Stats.mean(new), Stats.mean(old), words)
            }
            return when (period) {
                TrendPeriod.WEEK -> change(7, 7, 4, 4, "the week before")
                TrendPeriod.MONTH -> change(30, 30, 14, 14, "the 30 days before")
                TrendPeriod.YEAR -> change(30, 334, 14, 30, "the months before")
            }
        }
    }
}
