package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.runtime.Immutable
import com.hussainn7.equilibrium.core.engine.BriefEngine
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.LoadEngine
import com.hussainn7.equilibrium.core.engine.Stats
import com.hussainn7.equilibrium.ui.shell.DayLabel
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Where a day's load came from. Points on the 0–100 scale do not add up, because each one is
 * harder to earn than the last, so the effort behind them is split instead.
 *
 * @param detail "18:02, 55 min"; null for the rest of the day.
 * @param points whole points; all shares together give the load on the screen.
 */
@Immutable
data class LoadShare(val name: String, val detail: String?, val points: Int) {
    val isWorkout: Boolean get() = detail != null

    companion object {
        fun all(day: DaySummary, tau: Double): List<LoadShare> {
            val total = day.load.score.roundToInt()
            if (total <= 0 || day.load.raw <= 0) return emptyList()
            val workouts = day.record.workouts.sortedBy { it.start }
            val efforts = workouts.map { effort(it.load ?: 0.0, tau) }
            // Two apps may have recorded the same run, so workouts never take more than the whole day.
            val rest = (day.load.raw - efforts.sum()).coerceAtLeast(0.0)
            val points = split(total, efforts + rest)
            return workouts.mapIndexed { i, workout ->
                LoadShare(workout.name, "${DayLabel.time(workout.start)}, ${BriefEngine.duration(workout.durationMinutes)}", points[i])
            } + LoadShare(if (workouts.isEmpty()) "Your day" else "The rest of the day", null, points.last())
        }

        /** The other way round from [LoadEngine.score]. */
        private fun effort(score: Double, tau: Double): Double = -tau * ln(1 - score.coerceIn(0.0, 99.9) / 100)

        /** Whole parts that add up to [total]: the largest remainders get what rounding left over. */
        fun split(total: Int, weights: List<Double>): List<Int> {
            val sum = weights.sum()
            if (sum <= 0) return weights.map { 0 }
            val exact = weights.map { it / sum * total }
            val parts = exact.map { it.toInt() }.toMutableList()
            val byRemainder = exact.indices.sortedByDescending { exact[it] - parts[it] }
            for (i in byRemainder.take(total - parts.sum())) parts[i]++
            return parts
        }
    }
}

/**
 * Minutes in one heart-rate zone, against the days before.
 *
 * @param zone 0 is the easiest.
 */
@Immutable
data class ZoneTime(val zone: Int, val minutes: Double, val usual: ClosedFloatingPointRange<Double>?) {
    val name: String get() = LoadEngine.zoneLabels[zone]

    companion object {
        /** @param history the days before, oldest first. */
        fun all(day: DaySummary, history: List<DaySummary>): List<ZoneTime> {
            if (day.load.isEstimate) return emptyList()
            val earlier = history.filterNot { it.load.isEstimate }.takeLast(30).map { it.load.zoneMinutes }
            return day.load.zoneMinutes.mapIndexedNotNull { i, minutes ->
                val usual = Stats.usualRange(earlier.map { it[i] })
                // A zone you were not in and rarely are says nothing.
                ZoneTime(i, minutes, usual).takeIf { minutes >= 0.5 || (usual?.endInclusive ?: 0.0) >= 1 || i < 3 }
            }
        }
    }
}
