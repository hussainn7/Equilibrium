package com.hussainn7.equilibrium.core.data

import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.HRVKind
import com.hussainn7.equilibrium.core.model.JournalEntry
import com.hussainn7.equilibrium.core.model.JournalFactor
import com.hussainn7.equilibrium.core.model.Workout
import com.hussainn7.equilibrium.core.model.minutesBetween
import com.hussainn7.equilibrium.core.model.rounded
import com.hussainn7.equilibrium.core.model.shiftedBy
import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.sin

/**
 * Four months of a believable person: hard and easy days, late weekends, the odd
 * drink, and recovery that reacts to all of it. Nothing is generated past `now`.
 *
 * Every random number is drawn in the same order as in the Swift version. Keep it that way.
 */
class DemoData private constructor(val days: Map<String, DayRecord>, val journal: Map<String, JournalEntry>) {
    private class Day(val intensity: Double, val drank: Boolean, val stressed: Boolean)

    companion object {
        /** Sunday first: rest, hard, easy, medium, hard, rest, long. */
        private val weekPlan = listOf(0.0, 0.75, 0.3, 0.5, 0.8, 0.1, 0.7)
        private val workoutNames = listOf("Run", "Strength", "Ride", "Intervals", "Swim")
        private const val FRIDAY = 6
        private const val SATURDAY = 7
        private const val SUNDAY = 1
        private const val HEART_RATE_DAYS = 28

        fun generate(
            count: Int = 120,
            seed: ULong = 42uL,
            now: Instant = Instant.now(),
            zone: ZoneId = ZoneId.systemDefault(),
        ): DemoData {
            val random = SeededRandom(seed)
            val today = DayKey.of(now, zone)
            val days = LinkedHashMap<String, DayRecord>()
            val journal = LinkedHashMap<String, JournalEntry>()
            var yesterday = Day(intensity = 0.3, drank = false, stressed = false)

            for ((index, key) in DayKey.last(count, today).withIndex()) {
                val offset = count - 1 - index
                val date = checkNotNull(DayKey.date(key))
                val weekday = date.dayOfWeek.value % 7 + 1
                val weekend = weekday == SUNDAY || weekday == SATURDAY
                val day = Day(
                    intensity = intensity(weekday, random),
                    drank = random.chance(if (weekday == FRIDAY || weekday == SATURDAY) 0.45 else 0.05),
                    stressed = random.chance(if (weekend) 0.05 else 0.18),
                )
                val midnight = date.atStartOfDay(zone).toInstant()
                val wave = sin((count - offset) / 15.0 * PI) * 4
                val fitness = (count - offset).toDouble() / count

                // Night: a reaction to the day before.
                val drank = yesterday.drank
                val stressed = yesterday.stressed
                val toll = yesterday.intensity * 9 + (if (drank) 15 else 0) + (if (stressed) 8 else 0)
                val hrv = (66 + fitness * 5 + wave + random.double(-6.0, 6.0) - toll).coerceIn(22.0, 110.0)
                val rhr = (
                    55 - fitness * 2 - wave * 0.4 + random.double(-1.6, 1.6) + yesterday.intensity * 3 +
                        (if (drank) 6 else 0) + (if (stressed) 2 else 0)
                    ).coerceIn(42.0, 80.0)
                val respiratoryRate = 14.3 + random.double(-0.35, 0.35) + (if (drank) 0.8 else 0.0)
                val spo2 = 96.6 + random.double(-0.8, 0.8)
                val skinTemp = 33.8 + random.double(-0.25, 0.25) + (if (drank) 0.4 else 0.0)

                val wakeHour = 6.7 + (if (weekend) 1.2 else 0.0) + random.double(-0.35, 0.45)
                var wake = midnight.shiftedBy(wakeHour * 3600)
                // The demo always has last night, even when opened at 3 a.m.
                if (offset == 0 && wake > now) wake = now.shiftedBy(-15.0 * 60)
                val inBed = (478 + random.double(-50.0, 45.0) - (if (drank) 40 else 0) - (if (stressed) 25 else 0))
                    .coerceIn(300.0, 580.0)
                val night = demoNight("demo-$key", wake.shiftedBy(-inBed * 60), wake, random)

                // Day.
                val name = if (weekday == SATURDAY) {
                    "Long run"
                } else {
                    workoutNames[(random.next() % workoutNames.size.toULong()).toInt()]
                }
                val length = (32 + day.intensity * 45 + random.double(0.0, 12.0)).rounded()
                val startHour = if (weekend) 10 + random.double(-0.5, 1.0) else 17.6 + random.double(-0.8, 1.2)
                val start = midnight.shiftedBy((startHour * 60).rounded() * 60)
                val end = start.shiftedBy(length * 60)
                val isDistance = name.lowercase().contains("run") || name == "Ride"
                val workout = Workout(
                    id = "demo-workout-$key", name = name, start = start, end = end,
                    averageHR = (rhr + (187 - rhr) * (0.46 + day.intensity * 0.26)).rounded(),
                    calories = (length * (6 + day.intensity * 6)).rounded(),
                    distanceMeters = if (isDistance) (length * (if (name == "Ride") 430 else 175)).rounded() else null,
                ).takeIf { day.intensity > 0.2 && end <= now }

                val elapsed = if (offset == 0) {
                    ((minutesBetween(midnight, now) / 60 - 7) / 15).coerceIn(0.0, 1.0)
                } else {
                    1.0
                }
                val steps = (5200 + day.intensity * 5200 + random.double(0.0, 2600.0)) * elapsed
                val hasHeartRate = offset < HEART_RATE_DAYS

                days[key] = DayRecord(
                    date = key,
                    hrv = hrv.rounded(1),
                    hrvKind = HRVKind.RMSSD,
                    restingHR = rhr.rounded(),
                    respiratoryRate = respiratoryRate.rounded(1),
                    spo2 = spo2.rounded(1),
                    skinTemp = skinTemp.rounded(2),
                    steps = steps.toInt(),
                    distanceMeters = (steps * 0.74).rounded(),
                    activeCalories = (steps * 0.035 + (workout?.calories ?: 0.0)).rounded(),
                    vo2Max = (45 + fitness * 1.8).rounded(1),
                    sleepSessions = listOf(night),
                    workouts = listOfNotNull(workout),
                    hrSamples = if (hasHeartRate) {
                        demoHeartRate(midnight, night, workout, rhr, now, random)
                    } else {
                        emptyList()
                    },
                    syncedAt = now,
                    hrSyncedAt = if (hasHeartRate) now else null,
                )

                val factors = buildSet {
                    if (drank) add(JournalFactor.ALCOHOL)
                    if (stressed) add(JournalFactor.STRESS)
                    if (random.chance(0.18)) add(JournalFactor.LATE_CAFFEINE)
                    if (random.chance(0.3)) add(JournalFactor.SCREENS)
                    if (random.chance(0.15)) add(JournalFactor.MEDITATION)
                }
                if (offset in 1..<60 && random.chance(0.85)) journal[key] = JournalEntry(key, factors)

                yesterday = day
            }
            return DemoData(days, journal)
        }

        private fun intensity(weekday: Int, random: SeededRandom): Double {
            val base = weekPlan[weekday - 1]
            val wobble = random.double(-0.15, 0.15)
            return if (base == 0.0) 0.0 else (base + wobble).coerceIn(0.0, 1.0)
        }
    }
}
