package com.hussainn7.equilibrium.core.engine

import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.rounded
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max

/** Three broad states shared by all scores. */
enum class Zone {
    LOW, MEDIUM, HIGH;

    companion object {
        fun of(score: Double): Zone = if (score >= 65) HIGH else if (score >= 45) MEDIUM else LOW
    }
}

@Serializable
enum class RecoveryFactor(val weight: Double) {
    @SerialName("hrv") HRV(0.40),
    @SerialName("restingHR") RESTING_HR(0.25),
    @SerialName("sleep") SLEEP(0.25),
    @SerialName("respiratoryRate") RESPIRATORY_RATE(0.10),
}

data class RecoveryComponent(
    val factor: RecoveryFactor,
    /** 0–1, where 0.5 is a normal day for you. */
    val score: Double,
    /** Share of the final score after missing metrics are left out. */
    val weight: Double,
    val value: Double,
    /** Your normal, in the same unit as [value]. */
    val normal: Double?,
) {
    /** How far this factor moves the score away from an ordinary day, up or down. */
    val pull: Double
        get() {
            val ordinary = when (factor) {
                RecoveryFactor.SLEEP, RecoveryFactor.RESPIRATORY_RATE -> 0.85
                RecoveryFactor.HRV, RecoveryFactor.RESTING_HR -> 0.5
            }
            return (score - ordinary) * weight
        }
}

data class RecoveryResult(
    val date: String,
    /** 1–99. */
    val score: Int,
    val components: List<RecoveryComponent>,
    /** True until there are enough nights to know what is normal for you. */
    val isCalibrating: Boolean,
    /** Nights measured so far, this one included. */
    val nightsOfData: Int,
) {
    val zone: Zone get() = Zone.of(score.toDouble())

    /** Without HRV the score leans on resting heart rate and sleep, and says so. */
    val usesHRV: Boolean get() = components.any { it.factor == RecoveryFactor.HRV }
}

/**
 * Recovery compares last night with your own last 30 nights. HRV is compared on a
 * log scale because its distribution is skewed.
 */
object RecoveryEngine {
    const val HISTORY_LENGTH = 30

    private class Part(val factor: RecoveryFactor, val score: Double, val value: Double, val normal: Double?)

    fun compute(today: DayRecord, history: List<DayRecord>, sleepScore: Double?): RecoveryResult? {
        if (today.hrv == null && today.restingHR == null) return null

        fun earlier(value: (DayRecord) -> Double?) = history.mapNotNull(value).takeLast(HISTORY_LENGTH)

        val earlierHRV = earlier { record ->
            record.hrv?.takeIf { record.hrvKind == today.hrvKind && it > 0 }?.let(::ln)
        }
        val earlierRHR = earlier { it.restingHR }
        val hrvBaseline = Stats.baseline(earlierHRV)
        val rhrBaseline = Stats.baseline(earlierRHR)
        val respBaseline = Stats.baseline(earlier { it.respiratoryRate })
        val tempBaseline = Stats.baseline(earlier { it.skinTemp })

        val parts = buildList {
            today.hrv?.takeIf { it > 0 }?.let { hrv ->
                val score = hrvBaseline?.let { Stats.logistic(it.z(ln(hrv), minSD = 0.05) * 1.1) } ?: 0.5
                add(Part(RecoveryFactor.HRV, score, hrv, hrvBaseline?.let { exp(it.mean) }))
            }
            today.restingHR?.let { rhr ->
                val score = rhrBaseline?.let { Stats.logistic(-it.z(rhr, minSD = 1.0) * 1.1) } ?: 0.5
                add(Part(RecoveryFactor.RESTING_HR, score, rhr, rhrBaseline?.mean))
            }
            sleepScore?.let { add(Part(RecoveryFactor.SLEEP, (it / 100).coerceIn(0.1, 1.0), it, null)) }
            today.respiratoryRate?.let { resp ->
                // Only faster breathing than usual is a warning sign.
                val score = respBaseline?.let {
                    (0.85 - max(0.0, it.z(resp, minSD = 0.25) - 0.3) * 0.2).coerceIn(0.2, 0.85)
                } ?: 0.65
                add(Part(RecoveryFactor.RESPIRATORY_RATE, score, resp, respBaseline?.mean))
            }
        }

        val totalWeight = parts.sumOf { it.factor.weight }
        if (totalWeight <= 0) return null

        val components = parts.map {
            RecoveryComponent(it.factor, it.score, it.factor.weight / totalWeight, it.value, it.normal)
        }
        var score = components.sumOf { it.score * it.weight } * 100

        if (today.spo2 != null && today.spo2 < 92) score -= 7
        if (today.skinTemp != null && tempBaseline != null && tempBaseline.isReliable &&
            tempBaseline.z(today.skinTemp, minSD = 0.2) > 2
        ) {
            score -= 5
        }

        val earlierNights = max(earlierHRV.size, earlierRHR.size)
        return RecoveryResult(
            date = today.date,
            score = score.coerceIn(1.0, 99.0).rounded().toInt(),
            components = components,
            isCalibrating = earlierNights < Baseline.RELIABLE_COUNT,
            nightsOfData = earlierNights + 1,
        )
    }
}
