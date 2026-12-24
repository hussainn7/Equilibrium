package com.hussainn7.equilibrium.core.engine

import com.hussainn7.equilibrium.core.model.JournalEntry
import com.hussainn7.equilibrium.core.model.JournalFactor

data class FactorEffect(
    val factor: JournalFactor,
    val averageWith: Double,
    val averageWithout: Double,
    val daysWith: Int,
    val daysWithout: Int,
) {
    /** Recovery points gained or lost on days with this factor. */
    val delta: Double get() = averageWith - averageWithout
}

/**
 * Compares recovery on days with a factor and days without it. Only days you
 * logged are used, since an empty day says nothing about what you did.
 */
object JournalEngine {
    const val MINIMUM_DAYS = 3

    fun effects(entries: Map<String, JournalEntry>, recoveryByDay: Map<String, Int>): List<FactorEffect> {
        val logged = entries.values.mapNotNull { entry ->
            recoveryByDay[entry.date]?.let { entry.factors to it.toDouble() }
        }
        return JournalFactor.entries.mapNotNull { factor ->
            val (with, without) = logged.partition { (factors, _) -> factor in factors }
            if (with.size < MINIMUM_DAYS || without.size < MINIMUM_DAYS) return@mapNotNull null
            FactorEffect(
                factor = factor,
                averageWith = Stats.mean(with.map { it.second }),
                averageWithout = Stats.mean(without.map { it.second }),
                daysWith = with.size,
                daysWithout = without.size,
            )
        }.sortedBy { it.delta }
    }
}
