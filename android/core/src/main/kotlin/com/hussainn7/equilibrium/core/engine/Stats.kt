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

    fun logistic(x: Double): Double = 1 / (1 + exp(-x))
}
