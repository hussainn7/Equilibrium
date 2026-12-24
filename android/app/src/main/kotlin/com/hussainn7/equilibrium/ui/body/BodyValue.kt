package com.hussainn7.equilibrium.ui.body

import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.trends.TrendDay
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

/** Values that say something over months rather than days. */
enum class BodyValue(val label: String, val value: (TrendDay) -> Double?) {
    RESTING_HR("Resting heart rate", { it.restingHR }),
    HRV("HRV", { it.hrv }),
    VO2_MAX("VO₂ max", { it.vo2Max }),
    STEPS("Steps a day", { it.steps }),
    DISTANCE("Distance a day", { it.meters?.let(::length) }),
    ;

    /** Adds up over a day, so it is drawn from zero. */
    val isAmount: Boolean get() = this == STEPS || this == DISTANCE

    fun text(value: Double): String = when (this) {
        RESTING_HR -> "${Say.whole(value)} bpm"
        HRV -> "${Say.whole(value)} ms"
        VO2_MAX -> Say.number(value, 1)
        STEPS -> grouped((value / 10).roundToInt() * 10)
        DISTANCE -> distanceText(value)
    }

    fun axis(value: Double): String = when (this) {
        STEPS -> grouped(value.roundToInt())
        VO2_MAX, DISTANCE -> Say.number(value, if (value % 1 == 0.0) 0 else 1)
        RESTING_HR, HRV -> Say.whole(value)
    }

    /** One plain sentence about what it is. */
    val meaning: String
        get() = when (this) {
            RESTING_HR -> "Heartbeats a minute when you are fully at rest."
            HRV -> "The tiny differences in time between heartbeats while you sleep."
            VO2_MAX -> "How much oxygen you can use at full effort. It’s an estimate, so watch the direction."
            STEPS -> "All steps your band or phone counted, workouts included."
            DISTANCE -> "How far you went on foot in a day, workouts included."
        }
}

private fun grouped(value: Int): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(value)

/** @param length in the unit of [length]. */
internal fun distanceText(length: Double): String = "${Say.number(length, 1)} ${if (usesMiles()) "mi" else "km"}"

/** Metres in the unit the phone uses for roads. */
internal fun length(meters: Double): Double = meters / if (usesMiles()) 1609.344 else 1000.0

/** What was chosen in the phone's settings, otherwise what is common in its region. */
internal fun usesMiles(locale: Locale = Locale.getDefault()): Boolean = when (locale.getUnicodeLocaleType("ms")) {
    "metric" -> false
    "ussystem", "uksystem" -> true
    else -> locale.country in listOf("US", "GB", "LR", "MM")
}
