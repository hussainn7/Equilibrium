package com.hussainn7.equilibrium.ui.today.night

import com.hussainn7.equilibrium.core.engine.Baseline
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.Vital
import com.hussainn7.equilibrium.core.engine.VitalReading
import com.hussainn7.equilibrium.core.engine.VitalState
import com.hussainn7.equilibrium.core.engine.Words
import com.hussainn7.equilibrium.data.DataSource
import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.design.deviation

// How each vital is written and what it means, without medical claims.

/** The name on a row or screen. */
val Vital.title: String get() = if (this == Vital.HRV) shortLabel else label

/** Fits next to a number: "14.2 a min". */
val Vital.unitWord: String get() = if (this == Vital.RESPIRATORY_RATE) "a min" else unit

fun Vital.number(value: Double): String = Say.number(value, fractionDigits)

/**
 * "64 ms", or "+0.1 °C" for skin temperature, which only means something as a difference
 * from your usual. Null while that usual is unknown.
 */
fun Vital.text(value: Double, usual: Double?): String? = when {
    !isRelative -> "${number(value)} $unitWord"
    usual == null -> null
    else -> "${Say.signed(value - usual, fractionDigits)} $unitWord"
}

/** "49–66", or "within 0.5 °C" for a difference. */
fun Vital.rangeText(low: Double, high: Double): String =
    if (isRelative) "within ${number((high - low) / 2)} $unitWord" else "${number(low)}–${number(high)}"

val Vital.meaning: String
    get() = when (this) {
        Vital.HRV -> "The tiny differences in time between heartbeats. More than usual often means a rested body."
        Vital.RESTING_HR -> "Heartbeats a minute when you are fully at rest. Lower than usual often means a rested body."
        Vital.RESPIRATORY_RATE -> "Breaths a minute while you sleep. It hardly changes from night to night."
        Vital.SPO2 -> "How much oxygen your blood carried while you slept. It hardly changes for most people."
        Vital.SKIN_TEMP -> "How much warmer or cooler your skin was than on your usual night."
    }

val Vital.whatMovesIt: String
    get() = when (this) {
        Vital.HRV -> "Good sleep and easy days can raise it. A short night, alcohol, stress or a very hard day can lower it."
        Vital.RESTING_HR -> "A short night, alcohol, a late meal, stress, heat or a very hard day can raise it for a night or two."
        Vital.RESPIRATORY_RATE -> "Alcohol, a cold, heat or sleeping at altitude can raise it."
        Vital.SPO2 -> "Sleeping at altitude, a blocked nose or a loosely worn band can lower the reading."
        Vital.SKIN_TEMP -> "A warm room, a thick blanket, alcohol or feeling run-down can raise it."
    }

val VitalReading.valueText: String? get() = value?.let { vital.text(it, normal) }

/** Where the bubble sits on a gauge whose marks are the usual range. */
val VitalReading.place: Float? get() = deviation?.let(::gaugePlace)

/** @param deviation −1…1 is the usual range. */
internal fun gaugePlace(deviation: Double): Float = 0.5f + deviation.toFloat() * 0.22f

/** "As usual", "Above your usual". */
val VitalReading.verdict: String
    get() = when (state) {
        VitalState.NORMAL -> "As usual"
        VitalState.HIGH -> if (vital == Vital.SKIN_TEMP) "Warmer than usual" else "Above your usual"
        VitalState.LOW -> if (vital == Vital.SKIN_TEMP) "Cooler than usual" else "Below your usual"
        VitalState.CALIBRATING -> "Learning your usual"
        VitalState.MISSING -> "Not measured"
    }

/** Outside the range, but in the direction of a rested body. */
val VitalReading.isGoodNews: Boolean
    get() = vital == Vital.HRV && state == VitalState.HIGH || vital == Vital.RESTING_HR && state == VitalState.LOW

/** Why a value isn't there, with what would help. */
object MissingWords {
    fun vital(vital: Vital, source: DataSource): String = when {
        source == DataSource.HEALTH_CONNECT && vital == Vital.SPO2 ->
            "Fitbit doesn’t pass this on to Health Connect, so it can’t be shown here."
        source == DataSource.HEALTH_CONNECT && vital == Vital.SKIN_TEMP ->
            "Not every band measures this. Those that do need a few hours of sleep with the band on."
        else -> "Your band didn’t send this for the night. It needs a few hours of sleep with the band on."
    }

    /** Where the chart of HRV would be on Trends. */
    const val TREND_WITHOUT_HRV = "There’s no HRV for these days. It’s measured while you sleep with the band on."

    /** Under "What moved it" on Recovery. */
    const val RECOVERY_WITHOUT_HRV =
        "HRV is missing for this night. Resting heart rate, sleep and breathing count for more instead."
}

/** Where the numbers on a screen come from. */
val DataSource.words: String
    get() = when (this) {
        DataSource.HEALTH_CONNECT -> "Read from Health Connect."
        DataSource.DEMO -> "This is example data, not yours."
        DataSource.NONE -> "Saved on this phone."
    }

/** The headline of a night's vitals. */
fun vitalsVerdict(vitals: List<VitalReading>): String =
    if (vitals.any { it.value != null }) Words.vitals(vitals) else "No vitals for this night"

fun vitalsReason(day: DaySummary?, isToday: Boolean): String {
    val measured = day?.vitals.orEmpty().filter { it.value != null }
    if (day == null || measured.isEmpty()) {
        return if (isToday) {
            "They are measured while you sleep and show up once your band has synced."
        } else {
            "They are measured while you sleep with the band on."
        }
    }
    val known = measured.filter { it.state != VitalState.CALIBRATING }
    val out = known.filter { it.state.isOutOfRange }
    return when {
        known.isEmpty() -> "$LEARNING Until then you see what was measured."
        day.flagged.isNotEmpty() ->
            "A short night, alcohol, heat or feeling run-down can do that. Take it easy and see how the next night looks."
        out.isEmpty() -> "Measured while you slept, against your own last 30 nights."
        out.all { it.isGoodNews } -> "That is often a sign of a rested body."
        else -> "One value on one night happens often. It means little on its own."
    }
}

/** What one value outside or inside the usual range means. */
fun vitalReason(reading: VitalReading): String = when (reading.state) {
    VitalState.NORMAL -> "Inside the range where nearly all of your nights are."
    VitalState.HIGH, VitalState.LOW ->
        if (reading.isGoodNews) "That is often a sign of a rested body." else "One night means little. Several in a row are worth noticing."
    VitalState.CALIBRATING -> "$LEARNING Until then this is just what was measured."
    VitalState.MISSING -> ""
}

private val LEARNING = "Your usual takes ${Words.number(Baseline.RELIABLE_COUNT)} nights."
