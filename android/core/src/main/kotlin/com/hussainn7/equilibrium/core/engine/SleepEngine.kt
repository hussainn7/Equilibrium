package com.hussainn7.equilibrium.core.engine

import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.SleepStage
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class SleepConfig(
    /** Sleep need on an ordinary night, in minutes. */
    val baseNeedMinutes: Double = 456.0,
    /** How much of yesterday's debt is still felt today. */
    val debtDecay: Double = 0.85,
    /** Share of the debt added to tonight's need. */
    val debtRepayShare: Double = 0.2,
    val maxDebtRepayMinutes: Double = 60.0,
    val maxDebtMinutes: Double = 480.0,
)

data class SleepResult(
    val date: String,
    val sleptMinutes: Double,
    val napMinutes: Double,
    val needMinutes: Double,
    /** Slept ÷ need, 0–100. */
    val score: Double,
    /** Debt left after this night. */
    val debtMinutes: Double,
    /** Need for the night that follows this day. */
    val nextNeedMinutes: Double,
    /** How regular bed and wake times are compared with the four nights before, 0–100. */
    val consistency: Double?,
    val efficiency: Double?,
    val stageMinutes: Map<SleepStage, Double>,
    val bedTime: Instant?,
    val wakeTime: Instant?,
    val hasData: Boolean,
) {
    /** Deep plus REM. */
    val restorativeMinutes: Double
        get() = (stageMinutes[SleepStage.DEEP] ?: 0.0) + (stageMinutes[SleepStage.REM] ?: 0.0)
}

object SleepEngine {
    private class Times(val bed: Double, val wake: Double)

    /** Walks through all days in order, because debt and regularity carry over. */
    fun analyze(
        days: Map<String, DayRecord>,
        config: SleepConfig = SleepConfig(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Map<String, SleepResult> {
        if (days.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, SleepResult>()
        var debt = 0.0
        val recent = ArrayDeque<Times>()

        for (key in DayKey.keys(days.keys.min(), days.keys.max())) {
            val record = days[key]
            val main = record?.mainSleep
            val slept = record?.sleepSessions?.sumOf { it.minutesAsleep } ?: 0.0
            val hasData = main != null && slept > 0

            val need = config.baseNeedMinutes + repayment(debt, config)

            // Debt counts against the usual need, not against the repayment on top.
            // Otherwise everyone drifts to the maximum, however well they sleep.
            if (hasData) {
                debt = (debt * config.debtDecay + config.baseNeedMinutes - slept).coerceIn(0.0, config.maxDebtMinutes)
            }

            var consistency: Double? = null
            if (main != null) {
                val times = Times(minutesSinceNoon(main.start, zone), minutesSinceNoon(main.end, zone))
                if (recent.isNotEmpty()) {
                    val drift = Stats.mean(
                        recent.map { (circularDistance(it.bed, times.bed) + circularDistance(it.wake, times.wake)) / 2 },
                    )
                    consistency = (100 - drift / 90 * 50).coerceIn(0.0, 100.0)
                }
                recent.addLast(times)
                if (recent.size > 4) recent.removeFirst()
            }

            result[key] = SleepResult(
                date = key,
                sleptMinutes = slept,
                napMinutes = max(0.0, slept - (main?.minutesAsleep ?: 0.0)),
                needMinutes = need,
                score = if (hasData) min(100.0, slept / need * 100) else 0.0,
                debtMinutes = debt,
                nextNeedMinutes = config.baseNeedMinutes + repayment(debt, config),
                consistency = consistency,
                efficiency = main?.efficiency,
                stageMinutes = main?.stageMinutes ?: emptyMap(),
                bedTime = main?.start,
                wakeTime = main?.end,
                hasData = hasData,
            )
        }
        return result
    }

    private fun repayment(debt: Double, config: SleepConfig): Double =
        min(debt * config.debtRepayShare, config.maxDebtRepayMinutes)

    /** Counting from noon keeps times around midnight next to each other. */
    private fun minutesSinceNoon(instant: Instant, zone: ZoneId): Double {
        val time = instant.atZone(zone)
        return (time.hour * 60 + time.minute + 720) % 1440.0
    }

    private fun circularDistance(a: Double, b: Double): Double {
        val distance = abs(a - b)
        return min(distance, 1440 - distance)
    }
}
