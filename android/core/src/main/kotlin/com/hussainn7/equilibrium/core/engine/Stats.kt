package com.hussainn7.equilibrium.core.engine

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sqrt

/** Personal normal for one metric: mean ± standard deviation of recent days. */
data class Baseline(val mean: Double, val sd: Double, val count: Int) {
    val isReliable: Boolean get() = count >= RELIABLE_COUNT

    fun z(value: Double, minSD: Double = 0.0001): Double = (value - mean) / max(sd, minSD)

    companion object {
        /** Nights needed before a baseline is trusted. */
        const val RELIABLE_COUNT = 5
    }
}

object Stats {
    fun mean(values: List<Double>): Double = if (values.isEmpty()) 0.0 else values.sum() / values.size

    /** Sample standard deviation (n − 1). */
    fun standardDeviation(values: List<Double>): Double {
        if (values.size < 2) return 0.0
        val mean = mean(values)
        return sqrt(values.sumOf { (it - mean) * (it - mean) } / (values.size - 1))
    }

    /** Needs at least three values. */
    fun baseline(values: List<Double>): Baseline? =
        if (values.size < 3) null else Baseline(mean(values), standardDeviation(values), values.size)

    fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
    }

    /** Where most days fall: from the 20th to the 80th percentile. Needs a week of values. */
    fun usualRange(values: List<Double>): ClosedFloatingPointRange<Double>? {
        if (values.size < 7) return null
        val sorted = values.sorted()
        fun percentile(p: Double): Double {
            val position = p * (sorted.size - 1)
            val i = position.toInt()
            return if (i + 1 >= sorted.size) sorted[i] else sorted[i] + (sorted[i + 1] - sorted[i]) * (position - i)
        }
        return percentile(0.2)..percentile(0.8)
    }

    fun logistic(x: Double): Double = 1 / (1 + exp(-x))
}
