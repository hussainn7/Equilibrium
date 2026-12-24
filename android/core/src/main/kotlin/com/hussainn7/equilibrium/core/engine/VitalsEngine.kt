package com.hussainn7.equilibrium.core.engine

import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.rounded
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.max

@Serializable
enum class Vital(
    val label: String,
    val shortLabel: String,
    val unit: String,
    val fractionDigits: Int,
    /** Smallest half range, so a very steady history does not turn noise into alarms. */
    internal val minimumHalfRange: Double,
) {
    @SerialName("hrv") HRV("Heart rate variability", "HRV", "ms", 0, 8.0),
    @SerialName("restingHR") RESTING_HR("Resting heart rate", "Resting HR", "bpm", 0, 3.0),
    @SerialName("respiratoryRate") RESPIRATORY_RATE("Breathing rate", "Breathing", "rpm", 1, 0.8),
    @SerialName("spo2") SPO2("Blood oxygen", "Blood oxygen", "%", 0, 1.5),
    @SerialName("skinTemp") SKIN_TEMP("Skin temperature", "Skin temp", "°C", 1, 0.5),
    ;

    /** Shown as a difference from normal, because the plain number means nothing to people. */
    val isRelative: Boolean get() = this == SKIN_TEMP

    fun value(record: DayRecord): Double? = when (this) {
        HRV -> record.hrv
        RESTING_HR -> record.restingHR
        RESPIRATORY_RATE -> record.respiratoryRate
        SPO2 -> record.spo2
        SKIN_TEMP -> record.skinTemp
    }
}

@Serializable
enum class VitalState {
    @SerialName("normal") NORMAL,
    @SerialName("high") HIGH,
    @SerialName("low") LOW,
    @SerialName("calibrating") CALIBRATING,
    @SerialName("missing") MISSING,
    ;

    val isOutOfRange: Boolean get() = this == HIGH || this == LOW
}

data class VitalReading(
    val vital: Vital,
    val value: Double?,
    val state: VitalState,
    /** Your usual range; null while calibrating. */
    val low: Double?,
    val high: Double?,
    val normal: Double?,
)

/** Checks each overnight vital against your usual range (mean ± 1.65 SD over 30 nights). */
object VitalsEngine {
    fun evaluate(today: DayRecord, history: List<DayRecord>): List<VitalReading> =
        Vital.entries.map { reading(it, today, history) }

    private fun reading(vital: Vital, today: DayRecord, history: List<DayRecord>): VitalReading {
        val comparable = if (vital == Vital.HRV) history.filter { it.hrvKind == today.hrvKind } else history
        val baseline = Stats.baseline(comparable.mapNotNull(vital::value).takeLast(30))
        val value = vital.value(today)
        if (baseline == null || !baseline.isReliable) {
            val state = if (value == null) VitalState.MISSING else VitalState.CALIBRATING
            return VitalReading(vital, value, state, low = null, high = null, normal = baseline?.mean)
        }
        val half = max(1.65 * baseline.sd, vital.minimumHalfRange)
        var low = baseline.mean - half
        var high = baseline.mean + half
        if (vital == Vital.SPO2) {
            low = max(90.0, low)
            high = 100.0
        }
        // Compared as they are shown: 15.2 is inside a range of 13.6–15.2.
        fun shown(x: Double) = (if (vital.isRelative) x - baseline.mean else x).rounded(vital.fractionDigits)
        val state = when {
            value == null -> VitalState.MISSING
            shown(value) < shown(low) -> VitalState.LOW
            shown(value) > shown(high) -> VitalState.HIGH
            else -> VitalState.NORMAL
        }
        return VitalReading(vital, value, state, low, high, baseline.mean)
    }

    /**
     * Vitals worth a heads-up: two or more out of range today, or the same one
     * two days in a row. A high HRV is good news and never counts.
     */
    fun flagged(today: List<VitalReading>, yesterday: List<VitalReading>): List<Vital> {
        fun outOfRange(readings: List<VitalReading>) = readings
            .filter { it.state.isOutOfRange && !(it.vital == Vital.HRV && it.state == VitalState.HIGH) }
            .map { it.vital }

        val now = outOfRange(today)
        if (now.size >= 2) return now
        val before = outOfRange(yesterday)
        return now.filter { it in before }
    }
}
