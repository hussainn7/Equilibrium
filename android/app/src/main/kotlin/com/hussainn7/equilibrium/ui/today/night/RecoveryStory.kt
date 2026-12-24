package com.hussainn7.equilibrium.ui.today.night

import androidx.compose.runtime.Immutable
import com.hussainn7.equilibrium.core.ai.RecoveryExplainer
import com.hussainn7.equilibrium.core.engine.Baseline
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.RecoveryFactor
import com.hussainn7.equilibrium.core.engine.RecoveryResult
import com.hussainn7.equilibrium.core.engine.Stats
import com.hussainn7.equilibrium.core.engine.Vital
import com.hussainn7.equilibrium.core.engine.Zone
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.ui.charts.Usual
import com.hussainn7.equilibrium.ui.charts.settledRecovery
import com.hussainn7.equilibrium.ui.charts.shortDuration
import com.hussainn7.equilibrium.ui.charts.slept
import com.hussainn7.equilibrium.ui.design.deviation
import com.hussainn7.equilibrium.ui.design.gaugePosition
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Everything the Recovery screen says and shows about one morning, worked out once.
 *
 * @param history the 30 days before, oldest first.
 */
@Immutable
class RecoveryStory(key: String, day: DaySummary?, history: List<DaySummary>, isToday: Boolean) {
    /**
     * One thing that moved the score.
     *
     * @param vital null for sleep.
     * @param place 0…1 on the gauge. Right always lifts recovery.
     * @param points gained or lost, for the order.
     */
    data class Mover(
        val vital: Vital?, val name: String, val value: String, val comparison: String, val place: Float?, val points: Double,
    ) {
        val effect: String
            get() = when {
                points.roundToInt() == 0 -> "Hardly moved recovery"
                points > 0 -> "Lifted recovery"
                else -> "Lowered recovery"
            }
    }

    val result: RecoveryResult? = day?.recovery
    val usual: Usual? = Usual.of(history.mapNotNull { it.settledRecovery })
    val verdict: String = verdict(result)
    val reason: String = reason(day, isToday)

    /** Biggest effect first. */
    val movers: List<Mover> = day?.let { movers(it, history) }.orEmpty()
    val points: List<Pair<String, Double?>> = (history + listOfNotNull(day)).associateBy { it.date }.let { byDay ->
        DayKey.last(30, key).map { it to byDay[it]?.settledRecovery }
    }

    companion object {
        fun verdict(recovery: RecoveryResult?): String = when {
            recovery == null -> "No recovery yet"
            recovery.isCalibrating -> "Learning your usual"
            else -> when (recovery.zone) {
                Zone.HIGH -> "Well recovered"
                Zone.MEDIUM -> "Mostly recovered"
                Zone.LOW -> "Still recovering"
            }
        }

        /** The one thing that counted most. */
        fun reason(day: DaySummary?, isToday: Boolean): String {
            val recovery = day?.recovery ?: return when {
                day?.slept != null -> "Your sleep is in, but no resting heart rate came with it."
                isToday -> "It shows up here once your band has sent last night."
                else -> "Your band didn’t record this night."
            }
            if (recovery.isCalibrating) {
                return "Night ${recovery.nightsOfData} of ${Baseline.RELIABLE_COUNT}. " +
                    "Recovery compares you with yourself, so it needs a few nights first."
            }
            val isGood = recovery.score >= 58
            val first = if (isGood) recovery.components.maxByOrNull { it.pull } else recovery.components.minByOrNull { it.pull }
            if (first == null || abs(first.pull) < 0.02) return "Everything is close to your usual."
            return when (first.factor) {
                RecoveryFactor.HRV -> if (isGood) "Your HRV did most of the work." else "A low HRV held it back most."
                RecoveryFactor.RESTING_HR ->
                    if (isGood) "A low resting heart rate did most of the work." else "A raised resting heart rate held it back most."
                RecoveryFactor.SLEEP -> if (isGood) "Your sleep did most of the work." else "A short night held it back most."
                RecoveryFactor.RESPIRATORY_RATE ->
                    if (isGood) "Everything is close to your usual." else "Faster breathing than usual held it back most."
            }
        }

        fun movers(day: DaySummary, history: List<DaySummary>): List<Mover> {
            val recovery = day.recovery ?: return emptyList()
            val movers = recovery.components.mapNotNull { component ->
                val points = component.pull * 100
                when (component.factor) {
                    RecoveryFactor.HRV -> mover(day, Vital.HRV, "HRV", points) { it }
                    RecoveryFactor.RESTING_HR -> mover(day, Vital.RESTING_HR, "Resting heart rate", points) { -it }
                    // Slower breathing than usual is no news, only faster counts.
                    RecoveryFactor.RESPIRATORY_RATE -> mover(day, Vital.RESPIRATORY_RATE, "Breathing", points) { min(0.0, -it) }
                    RecoveryFactor.SLEEP -> sleep(day, history, points)
                }
            }.toMutableList()

            // These two only ever take something off, and only when they are far out.
            var loss = RecoveryExplainer.extraLoss(recovery)
            if ((day.record.spo2 ?: 100.0) < 92) {
                mover(day, Vital.SPO2, "Blood oxygen", -7.0) { min(0.0, it) }?.let { movers += it }
                loss -= 7
            }
            mover(day, Vital.SKIN_TEMP, "Skin temperature", if (loss >= 3) -5.0 else 0.0) { min(0.0, -it) }?.let { movers += it }
            return movers.sortedByDescending { abs(it.points.roundToInt()) }
        }

        private fun mover(day: DaySummary, vital: Vital, name: String, points: Double, direction: (Double) -> Double): Mover? {
            val reading = day.vital(vital) ?: return null
            val value = reading.valueText ?: return null
            val comparison = reading.normal?.let { if (vital.isRelative) "from your usual" else "usual ${vital.number(it)}" }
            return Mover(vital, name, value, comparison ?: "learning your usual", reading.deviation?.let { gaugePlace(direction(it)) }, points)
        }

        private fun sleep(day: DaySummary, history: List<DaySummary>, points: Double): Mover? {
            val sleep = day.sleep?.takeIf { it.hasData } ?: return null
            val range = Stats.usualRange(history.mapNotNull { past -> past.sleep?.takeIf { it.hasData }?.score })
                ?.let { SleepStory.atLeast(10.0, it) }
            return Mover(
                vital = null, name = "Sleep", value = sleep.sleptMinutes.shortDuration, comparison = "needed ${sleep.needMinutes.shortDuration}",
                place = range?.let { gaugePosition(sleep.score, it.start, it.endInclusive) }, points = points,
            )
        }
    }
}

/** For people who chose words instead of scores. */
val Zone.word: String
    get() = when (this) {
        Zone.LOW -> "Low"
        Zone.MEDIUM -> "Medium"
        Zone.HIGH -> "High"
    }
