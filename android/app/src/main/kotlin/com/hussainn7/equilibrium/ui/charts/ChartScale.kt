package com.hussainn7.equilibrium.ui.charts

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/** The values a chart covers from bottom to top, and the ones that get a label. */
data class ChartScale(val low: Double, val high: Double, val ticks: List<Double>) {
    /** 0 at the bottom, 1 at the top. Values off the scale rest on its edge. */
    fun position(value: Double): Float =
        if (high > low) ((value - low) / (high - low)).coerceIn(0.0, 1.0).toFloat() else 0.5f

    companion object {
        /**
         * A scale that starts and ends on a labelled value and has two or three steps.
         *
         * @param finest the smallest step whose labels still differ once rounded.
         */
        fun fitting(values: List<Double>, band: ClosedFloatingPointRange<Double>? = null, finest: Double = 1.0): ChartScale {
            val all = values + listOfNotNull(band?.start, band?.endInclusive)
            if (all.isEmpty()) return covering(0.0..100.0)
            var low = all.min()
            var high = all.max()
            // A steady week should look steady, so the scale never zooms in on tiny changes.
            val least = max(finest * 2, abs(low + high) / 2 * 0.08)
            if (high - low < least) {
                val middle = (low + high) / 2
                low = middle - least / 2
                high = middle + least / 2
            }
            val step = steps.firstOrNull { it >= finest && ceil(high / it) - floor(low / it) <= 3 } ?: (high - low)
            val first = floor(low / step).toInt()
            val last = ceil(high / step).toInt()
            return ChartScale(first * step, last * step, (first..last).map { it * step })
        }

        /** A fixed scale with labels at round values. */
        fun covering(domain: ClosedFloatingPointRange<Double>, step: Double? = null): ChartScale {
            val span = domain.endInclusive - domain.start
            val by = step ?: steps.firstOrNull { span / it <= 3 } ?: span
            if (by <= 0) return ChartScale(domain.start, domain.endInclusive, listOf(domain.start))
            val ticks = (ceil(domain.start / by).toInt()..floor(domain.endInclusive / by).toInt()).map { it * by }
            return ChartScale(domain.start, domain.endInclusive, ticks)
        }

        /** Sleep, in minutes: from nothing up to the first even hour above the longest night. */
        fun hours(minutes: List<Double>): ChartScale {
            val top = max(480.0, minutes.maxOrNull() ?: 0.0)
            return covering(0.0..ceil(top / 120) * 120, step = if (top > 960) 480.0 else 240.0)
        }

        /** Something counted from zero, such as steps. */
        fun fromZero(values: List<Double>): ChartScale {
            val fitted = fitting(values + 0.0)
            return ChartScale(0.0, fitted.high, fitted.ticks.filter { it >= 0 })
        }

        private val steps = listOf(
            0.1, 0.2, 0.5, 1.0, 2.0, 5.0, 10.0, 20.0, 25.0, 50.0, 100.0, 200.0, 500.0, 1000.0, 2000.0, 2500.0, 5000.0, 10000.0,
            20000.0, 50000.0,
        )
    }
}
