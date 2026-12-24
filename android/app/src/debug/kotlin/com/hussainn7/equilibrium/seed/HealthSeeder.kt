package com.hussainn7.equilibrium.seed

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Percentage
import androidx.health.connect.client.units.Temperature
import androidx.health.connect.client.units.TemperatureDelta
import com.hussainn7.equilibrium.core.data.DemoData
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.SleepSession
import com.hussainn7.equilibrium.core.model.SleepStage
import com.hussainn7.equilibrium.core.model.Workout
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class HealthSeeder(private val client: HealthConnectClient) {
    private val zone = ZoneId.systemDefault()

    suspend fun run(): Int {
        val now = Instant.now()
        for (type in types) client.deleteRecords(type, TimeRangeFilter.before(now))
        val records = DemoData.generate(count = DAYS, now = now).days.values.flatMap { records(it, now) }
        records.chunked(500).forEach { client.insertRecords(it) }
        return records.size
    }

    private fun records(day: DayRecord, now: Instant): List<Record> = buildList {
        val midnight = checkNotNull(DayKey.startOfDay(day.date))
        day.mainSleep?.let { night ->
            add(sleep(night))
            addAll(overnight(day, night))
        }
        day.workouts.forEach { add(exercise(it)) }
        day.hrSamples.groupBy { it.t.epochSecond / 3600 }.values.forEach { hour ->
            val start = hour.first().t
            val end = hour.last().t.plusSeconds(1)
            val samples = hour.map { HeartRateRecord.Sample(it.t, it.bpm.toLong()) }
            add(HeartRateRecord(start, offset(start), end, offset(end), samples, metadata()))
        }

        val noon = midnight + Duration.ofHours(12)
        val evening = minOf(midnight + Duration.ofHours(20), now)
        day.steps?.takeIf { it > 0 && noon < evening }?.let {
            add(StepsRecord(noon, offset(noon), evening, offset(evening), it.toLong(), metadata()))
        }
        day.distanceMeters?.takeIf { it > 0 && noon < evening }?.let {
            add(DistanceRecord(noon, offset(noon), evening, offset(evening), Length.meters(it), metadata()))
        }
        // Like Fitbit: rest included, hour by hour, with the active part between 5 and 6 pm.
        for (hour in 0L..<24L) {
            val start = midnight + Duration.ofHours(hour)
            val end = start + Duration.ofHours(1)
            if (end > now) break
            val active = if (hour == 17L) day.activeCalories ?: 0.0 else 0.0
            add(
                TotalCaloriesBurnedRecord(
                    start, offset(start), end, offset(end), Energy.kilocalories(RESTING_PER_HOUR + active), metadata(),
                ),
            )
        }
    }

    private fun sleep(night: SleepSession) = SleepSessionRecord(
        night.start, offset(night.start), night.end, offset(night.end), metadata(),
        stages = night.stages.map { SleepSessionRecord.Stage(it.start, it.end, stage(it.stage)) },
    )

    private fun overnight(day: DayRecord, night: SleepSession): List<Record> = buildList {
        val middle = night.start + Duration.ofHours(3)
        day.hrv?.let { hrv ->
            for (hour in 1L..4L) {
                val at = night.start + Duration.ofHours(hour)
                add(HeartRateVariabilityRmssdRecord(at, offset(at), hrv + (if (hour % 2 == 0L) 5 else -5), metadata()))
            }
            // Before going to sleep, so it must not count.
            val early = night.start - Duration.ofHours(1)
            add(HeartRateVariabilityRmssdRecord(early, offset(early), 15.0, metadata()))
        }
        day.restingHR?.let { add(RestingHeartRateRecord(night.end, offset(night.end), it.toLong(), metadata())) }
        day.respiratoryRate?.let { add(RespiratoryRateRecord(middle, offset(middle), it, metadata())) }
        day.spo2?.let { add(OxygenSaturationRecord(middle, offset(middle), Percentage(it), metadata())) }
        day.vo2Max?.let { add(Vo2MaxRecord(night.end, offset(night.end), metadata(), it, 0)) }
        day.skinTemp?.let {
            add(
                SkinTemperatureRecord(
                    night.start, offset(night.start), night.end, offset(night.end), metadata(),
                    deltas = listOf(SkinTemperatureRecord.Delta(middle, TemperatureDelta.celsius(it - SKIN_BASELINE))),
                    baseline = Temperature.celsius(SKIN_BASELINE),
                ),
            )
        }
    }

    private fun exercise(workout: Workout) = ExerciseSessionRecord(
        workout.start, offset(workout.start), workout.end, offset(workout.end), metadata(),
        exerciseType = when (workout.name) {
            "Ride" -> ExerciseSessionRecord.EXERCISE_TYPE_BIKING
            "Swim" -> ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL
            "Strength" -> ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING
            "Intervals" -> ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING
            else -> ExerciseSessionRecord.EXERCISE_TYPE_RUNNING
        },
    )

    private fun stage(stage: SleepStage): Int = when (stage) {
        SleepStage.AWAKE -> SleepSessionRecord.STAGE_TYPE_AWAKE
        SleepStage.LIGHT -> SleepSessionRecord.STAGE_TYPE_LIGHT
        SleepStage.DEEP -> SleepSessionRecord.STAGE_TYPE_DEEP
        SleepStage.REM -> SleepSessionRecord.STAGE_TYPE_REM
        SleepStage.UNKNOWN -> SleepSessionRecord.STAGE_TYPE_UNKNOWN
    }

    private fun metadata() = Metadata.autoRecorded(Device(type = Device.TYPE_FITNESS_BAND))

    private fun offset(at: Instant): ZoneOffset = zone.rules.getOffset(at)

    companion object {
        private const val DAYS = 60
        private const val RESTING_PER_HOUR = 70.0
        private const val SKIN_BASELINE = 33.8

        private val types = setOf(
            SleepSessionRecord::class, HeartRateRecord::class, HeartRateVariabilityRmssdRecord::class,
            RestingHeartRateRecord::class, RespiratoryRateRecord::class, OxygenSaturationRecord::class,
            SkinTemperatureRecord::class, StepsRecord::class, DistanceRecord::class, TotalCaloriesBurnedRecord::class,
            ExerciseSessionRecord::class, Vo2MaxRecord::class,
        )

        val permissions: Set<String> = types.map { HealthPermission.getWritePermission(it) }.toSet()
    }
}
