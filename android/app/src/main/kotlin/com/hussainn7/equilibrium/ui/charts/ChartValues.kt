package com.hussainn7.equilibrium.ui.charts

import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.engine.Baseline
import com.hussainn7.equilibrium.core.engine.BriefEngine
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.Stats
import com.hussainn7.equilibrium.core.engine.VitalReading
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

// The values charts and sentences are made of. Null means "not known", never zero.

/** Recovery once there is enough to compare with. First estimates stay out of charts. */
val DaySummary.settledRecovery: Double? get() = recovery?.takeUnless { it.isCalibrating }?.score?.toDouble()

/** A day without any activity data has no load, which is not the same as a rest day. */
val DaySummary.measuredLoad: Double?
    get() {
        val isMeasured = record.hrSamples.isNotEmpty() || record.steps != null || record.workouts.isNotEmpty()
        return load.score.takeIf { isMeasured || it > 0 }
    }

/** The range of load that suited this day, once the app knows what is usual. */
val DaySummary.range: ClosedFloatingPointRange<Double>?
    get() = balance.target.takeIf { balance.state != BalanceState.UNKNOWN && recovery?.isCalibrating == false }

/** Minutes asleep, naps included. */
val DaySummary.slept: Double? get() = sleep?.takeIf { it.hasData }?.sleptMinutes

val DaySummary.clockHours: ClockHours?
    get() {
        val sleep = sleep?.takeIf { it.hasData } ?: return null
        return ClockHours.of(date, sleep.bedTime ?: return null, sleep.wakeTime ?: return null)
    }

/**
 * Your usual for one value: the average, and where most days fell.
 *
 * @param range null until there is a week of values.
 */
data class Usual(val average: Double, val range: ClosedFloatingPointRange<Double>?) {
    companion object {
        fun of(values: List<Double>): Usual? =
            if (values.size < Baseline.RELIABLE_COUNT) null else Usual(Stats.mean(values), Stats.usualRange(values))

        /** The range a vital is checked against, so it means the same on every screen. */
        fun of(reading: VitalReading): Usual? {
            return Usual(reading.normal ?: return null, (reading.low ?: return null)..(reading.high ?: return null))
        }
    }
}

/** Numbers and names the way the app writes them. */
object Say {
    fun whole(value: Double): String = "${value.roundToInt()}"

    /** For the axis of a sleep chart: "0", "4 h", "8 h". */
    fun hourLabel(minutes: Double): String = if (minutes == 0.0) "0" else "${(minutes / 60).roundToInt()} h"

    /** To the nearest five minutes, for differences that aren't exact anyway. */
    fun about(minutes: Double): String = duration(max(5.0, (minutes / 5).roundToInt() * 5.0))

    /** "1 h 25 min", kept on one line inside a sentence. */
    fun duration(minutes: Double): String = BriefEngine.duration(minutes).replace(' ', '\u00A0')

    fun number(value: Double, digits: Int): String {
        // Avoids "-0.0".
        val clean = if (abs(value) < 10.0.pow(-digits) / 2) 0.0 else value
        return String.format(Locale.getDefault(), "%.${digits}f", clean)
    }

    fun signed(value: Double, digits: Int): String {
        val size = number(abs(value), digits)
        return if (size == number(0.0, digits)) size else (if (value > 0) "+" else "−") + size
    }
}
