package com.hussainn7.equilibrium.core.engine

import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.HRSample
import com.hussainn7.equilibrium.core.model.Workout
import com.hussainn7.equilibrium.core.model.minutesBetween
import java.time.Instant
import kotlin.math.exp
import kotlin.math.max

data class LoadConfig(
    val age: Int = 30,
    val maxHROverride: Double? = null,
    /** Time constant of the 0–100 curve. Larger values make high loads harder to reach. */
    val tau: Double = 450.0,
) {
    /** Manual value, otherwise the Tanaka estimate (208 − 0.7 × age). */
    val maxHR: Double get() = maxHROverride ?: (208 - 0.7 * age)
}

data class LoadResult(
    /** 0–100. */
    val score: Double,
    val raw: Double,
    /** Minutes per intensity zone, easiest first. */
    val zoneMinutes: List<Double>,
    val averageHR: Double?,
    val peakHR: Double?,
    /**
     * True when there was no minute-by-minute heart rate and load is estimated
     * from workouts and steps.
     */
    val isEstimate: Boolean,
) {
    /** Minutes at moderate effort or above. */
    val activeMinutes: Double get() = zoneMinutes.drop(2).sum()
}

/**
 * Cardiovascular load. Every minute is weighted by how deep it sits in the
 * heart-rate reserve (a TRIMP variant), summed, and bent onto 0–100 so that each
 * extra point costs more than the last.
 */
object LoadEngine {
    /** Lower zone bounds as a share of heart-rate reserve (Karvonen). */
    val zoneLowerBounds = listOf(0.20, 0.30, 0.45, 0.60, 0.72, 0.85)
    val zoneWeights = listOf(0.5, 1.0, 2.5, 5.0, 8.0, 11.0)
    val zoneLabels = listOf("Very light", "Light", "Moderate", "Hard", "Very hard", "Max")

    /** Used when no resting heart rate is known yet. */
    const val DEFAULT_RESTING_HR = 62.0

    /** A gap in the data never counts for more than this many minutes. */
    private const val MAX_GAP_MINUTES = 5.0

    fun score(raw: Double, tau: Double = 450.0): Double = if (raw > 0) 100 * (1 - exp(-raw / tau)) else 0.0

    fun zoneIndex(reserve: Double): Int? = zoneLowerBounds.indexOfLast { reserve >= it }.takeIf { it >= 0 }

    private class Accumulated(
        val raw: Double = 0.0,
        val zones: List<Double> = List(zoneWeights.size) { 0.0 },
        val average: Double? = null,
        val peak: Double? = null,
    )

    private fun accumulate(samples: List<HRSample>, restingHR: Double, maxHR: Double): Accumulated {
        if (samples.isEmpty() || maxHR <= restingHR + 20) return Accumulated()
        var raw = 0.0
        val zones = DoubleArray(zoneWeights.size)
        val sorted = samples.sortedBy { it.t }
        var previous: Instant? = null
        for (sample in sorted) {
            val minutes = previous?.let { minutesBetween(it, sample.t).coerceIn(0.0, MAX_GAP_MINUTES) } ?: 1.0
            previous = sample.t
            val zone = zoneIndex((sample.bpm - restingHR) / (maxHR - restingHR)) ?: continue
            raw += zoneWeights[zone] * minutes
            zones[zone] += minutes
        }
        return Accumulated(raw, zones.toList(), Stats.mean(sorted.map { it.bpm }), sorted.maxOf { it.bpm })
    }

    fun day(record: DayRecord, config: LoadConfig = LoadConfig()): LoadResult {
        val resting = record.restingHR ?: DEFAULT_RESTING_HR
        val maxHR = config.maxHR

        if (record.hrSamples.isNotEmpty()) {
            val sum = accumulate(record.hrSamples, resting, maxHR)
            return LoadResult(
                score = score(sum.raw, config.tau), raw = sum.raw, zoneMinutes = sum.zones,
                averageHR = sum.average, peakHR = sum.peak, isEstimate = false,
            )
        }
        record.zoneMinutes?.let { zones ->
            val raw = zones.zip(zoneWeights).sumOf { (minutes, weight) -> minutes * weight }
            return LoadResult(
                score = score(raw, config.tau), raw = raw, zoneMinutes = zones,
                averageHR = null, peakHR = null, isEstimate = false,
            )
        }
        return estimate(record, config)
    }

    /** From workouts and steps alone. Leaves out most of what a body does between workouts. */
    private fun estimate(record: DayRecord, config: LoadConfig, everyday: Everyday? = null): LoadResult {
        val resting = record.restingHR ?: DEFAULT_RESTING_HR
        val maxHR = config.maxHR
        val steps = (record.steps ?: 0).coerceAtLeast(0).toDouble()
        var raw = 0.0
        val zones = DoubleArray(zoneWeights.size)
        for (workout in record.workouts) {
            val averageHR = workout.averageHR ?: continue
            if (maxHR <= resting + 20) continue
            val zone = zoneIndex((averageHR - resting) / (maxHR - resting)) ?: continue
            raw += zoneWeights[zone] * workout.durationMinutes
            zones[zone] += workout.durationMinutes
        }
        raw += steps / 1000 * 2
        if (everyday != null) raw += everyday.raw * (steps / everyday.steps).coerceIn(0.0, 1.5)
        return LoadResult(
            score = score(raw, config.tau), raw = raw, zoneMinutes = zones.toList(),
            averageHR = null, peakHR = null, isEstimate = true,
        )
    }

    /** What estimates of this person miss on a usual day. */
    private class Everyday(val raw: Double, val steps: Double)

    private fun everyday(records: List<DayRecord>, loads: List<LoadResult>, config: LoadConfig): Everyday? {
        val measured = records.zip(loads).filter { (record, load) -> !load.isEstimate && (record.steps ?: 0) > 0 }.takeLast(60)
        if (measured.size < 5) return null
        return Everyday(
            raw = Stats.median(measured.map { (record, load) -> max(0.0, load.raw - estimate(record, config).raw) }),
            steps = Stats.median(measured.map { (record, _) -> (record.steps ?: 0).toDouble() }),
        )
    }

    /**
     * The loads of a whole history, oldest first. Fetching months of minute-by-minute heart
     * rate is slow, so older days are estimates. They are topped up with the everyday
     * movement the measured days show. Otherwise every past month looks easy.
     */
    fun days(records: List<DayRecord>, config: LoadConfig = LoadConfig()): List<LoadResult> {
        val loads = records.map { day(it, config) }
        val everyday = everyday(records, loads, config) ?: return loads
        return records.zip(loads) { record, load -> if (load.isEstimate) estimate(record, config, everyday) else load }
    }

    /** Load of a single workout on the same 0–100 scale. */
    fun workout(workout: Workout, record: DayRecord, config: LoadConfig = LoadConfig()): Double? {
        val resting = record.restingHR ?: DEFAULT_RESTING_HR
        val samples = record.hrSamples.filter { it.t >= workout.start && it.t <= workout.end }
        if (samples.size >= 3) return score(accumulate(samples, resting, config.maxHR).raw, config.tau)
        val averageHR = workout.averageHR ?: return null
        if (config.maxHR <= resting + 20) return null
        val zone = zoneIndex((averageHR - resting) / (config.maxHR - resting)) ?: return 0.0
        return score(zoneWeights[zone] * workout.durationMinutes, config.tau)
    }
}
