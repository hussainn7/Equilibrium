package com.hussainn7.equilibrium.core.data

import com.hussainn7.equilibrium.core.model.HRSample
import com.hussainn7.equilibrium.core.model.SleepSession
import com.hussainn7.equilibrium.core.model.SleepStage
import com.hussainn7.equilibrium.core.model.StageSpan
import com.hussainn7.equilibrium.core.model.Workout
import com.hussainn7.equilibrium.core.model.minutesBetween
import com.hussainn7.equilibrium.core.model.rounded
import com.hussainn7.equilibrium.core.model.shiftedBy
import java.time.Instant
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Ninety-minute cycles: deep sleep early, REM late, a few short wake-ups. */
internal fun demoNight(id: String, bed: Instant, wake: Instant, random: SeededRandom): SleepSession {
    val spans = mutableListOf<StageSpan>()
    var cursor = bed

    fun add(stage: SleepStage, minutes: Double) {
        if (minutesBetween(cursor, wake) <= 0.5) return
        val end = minOf(cursor.shiftedBy((minutes * 2).rounded() * 30), wake)
        if (end <= cursor) return
        if (spans.lastOrNull()?.stage == stage) {
            spans[spans.lastIndex] = spans.last().copy(end = end)
        } else {
            spans += StageSpan(stage, cursor, end)
        }
        cursor = end
    }

    add(SleepStage.AWAKE, random.double(4.0, 14.0))
    var cycle = 0
    while (minutesBetween(cursor, wake) > 1) {
        add(SleepStage.LIGHT, random.double(16.0, 30.0))
        add(SleepStage.DEEP, max(0.0, random.double(26.0, 40.0) - cycle * 11))
        add(SleepStage.LIGHT, random.double(10.0, 22.0))
        if (random.chance(0.35)) add(SleepStage.AWAKE, random.double(1.5, 6.0))
        add(SleepStage.REM, 8 + cycle * 8 + random.double(0.0, 8.0))
        cycle += 1
    }
    val awake = spans.filter { it.stage == SleepStage.AWAKE }.sumOf { it.minutes }
    return SleepSession(
        id = id, start = bed, end = wake,
        minutesAsleep = (minutesBetween(bed, wake) - awake).rounded(), minutesAwake = awake.rounded(),
        stages = spans, isMainSleep = true,
    )
}

internal fun demoHeartRate(
    midnight: Instant,
    night: SleepSession,
    workout: Workout?,
    rhr: Double,
    now: Instant,
    random: SeededRandom,
): List<HRSample> {
    val samples = mutableListOf<HRSample>()
    var drift = 0.0
    for (minute in 0..<1440 step 2) {
        val t = midnight.plusSeconds(minute * 60L)
        val noise = random.double(-1.0, 1.0)
        val bump = random.double(0.0, 1.0)
        if (t > now) break
        // A slow random walk looks like a day; plain noise looks like static.
        drift = drift * 0.93 + noise * 3.2
        val average = workout?.averageHR
        val bpm = when {
            t >= night.start && t < night.end ->
                rhr + 7 - sin(progress(t, night.start, night.end) * PI) * 7 + drift * 0.3
            average != null && t >= workout.start && t < workout.end -> {
                val progress = progress(t, workout.start, workout.end)
                val shape = min(1.0, progress * 6) * (0.94 + 0.12 * progress)
                rhr + 20 + (average - rhr - 14) * shape + drift * 1.2
            }
            else -> rhr + 19 + drift * 1.9 + (if (bump < 0.06) 14 else 0)
        }
        samples += HRSample(t, bpm.coerceIn(38.0, 196.0).rounded())
    }
    return samples
}

private fun progress(t: Instant, start: Instant, end: Instant): Double =
    minutesBetween(start, t) / minutesBetween(start, end)
