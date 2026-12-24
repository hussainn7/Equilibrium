package com.hussainn7.equilibrium.ui.trends

import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.charts.shortDuration

/** @param length days the sentences look at. */
enum class TrendPeriod(val label: String, val length: Int) { WEEK("Week", 7), MONTH("Month", 30), YEAR("Year", 364) }

/** One value that can be drawn over time. */
enum class TrendMeasure(val label: String, val value: (TrendDay) -> Double?) {
    RECOVERY("Recovery", { it.recovery }),
    LOAD("Load", { it.load }),
    SLEEP("Sleep", { it.slept }),
    RESTING_HR("Resting heart rate", { it.restingHR }),
    HRV("HRV", { it.hrv }),
    ;

    /** For the middle of a sentence. */
    val word: String get() = if (this == HRV) label else label.lowercase()
    val isScore: Boolean get() = this == RECOVERY || this == LOAD

    /** With its unit: "64", "7 h 12", "53 bpm". */
    fun text(value: Double): String = when (this) {
        RECOVERY, LOAD -> Say.whole(value)
        SLEEP -> value.shortDuration
        RESTING_HR -> "${Say.whole(value)} bpm"
        HRV -> "${Say.whole(value)} ms"
    }
}

/**
 * A page of Trends.
 *
 * @param measure the value a comparison looks at.
 * @param comparisons what "Compare with" offers: nothing already on the page, and neither HRV
 * nor resting heart rate next to recovery, because recovery is mostly made of them.
 */
enum class TrendMetric(val label: String, val measure: TrendMeasure, val comparisons: List<TrendMeasure>) {
    BALANCE("Balance", TrendMeasure.LOAD, listOf(TrendMeasure.SLEEP, TrendMeasure.RESTING_HR, TrendMeasure.HRV)),
    RECOVERY("Recovery", TrendMeasure.RECOVERY, listOf(TrendMeasure.SLEEP, TrendMeasure.LOAD)),
    LOAD(
        "Load", TrendMeasure.LOAD, listOf(TrendMeasure.RECOVERY, TrendMeasure.SLEEP, TrendMeasure.RESTING_HR, TrendMeasure.HRV),
    ),
    SLEEP(
        "Sleep", TrendMeasure.SLEEP, listOf(TrendMeasure.RECOVERY, TrendMeasure.LOAD, TrendMeasure.RESTING_HR, TrendMeasure.HRV),
    ),
    HEART_RATE("Heart rate", TrendMeasure.RESTING_HR, listOf(TrendMeasure.LOAD, TrendMeasure.SLEEP)),
}
