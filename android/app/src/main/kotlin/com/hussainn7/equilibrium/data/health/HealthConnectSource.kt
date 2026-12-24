package com.hussainn7.equilibrium.data.health

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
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
import androidx.health.connect.client.units.Energy
import com.hussainn7.equilibrium.core.data.HealthSource
import com.hussainn7.equilibrium.core.data.NotSharedException
import com.hussainn7.equilibrium.core.data.SyncMetric
import com.hussainn7.equilibrium.core.data.SyncStep
import com.hussainn7.equilibrium.core.data.SyncWindow
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.HRVKind
import com.hussainn7.equilibrium.core.model.Workout
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.reflect.KClass

/** Fitbit, Pixel Watch and anything else that writes to Health Connect. */
class HealthConnectSource(
    client: HealthConnectClient,
    private val granted: Set<String>,
    private val hasSkinTemperature: Boolean,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val now: Instant = Instant.now(),
) : HealthSource {
    private val reader = HealthConnectReader(client, zone)

    override fun steps(window: SyncWindow): List<SyncStep> {
        val from = readable(window.from, window.to)
        val query = Query(from, window.to)
        return listOfNotNull(
            step(SyncMetric.SLEEP, SleepSessionRecord::class, fetch = query::sleep) { copy(sleepSessions = it) },
            step(
                SyncMetric.HRV, HeartRateVariabilityRmssdRecord::class,
                fetch = { query.overnight(HeartRateVariabilityRmssdRecord::class) { listOf(it.reading(zone)) } },
            ) { copy(hrv = it, hrvKind = HRVKind.RMSSD) },
            step(
                SyncMetric.RESTING_HR, RestingHeartRateRecord::class,
                fetch = { query.latest(RestingHeartRateRecord::class) { it.reading(zone) } },
            ) { copy(restingHR = it) },
            step(
                SyncMetric.RESPIRATORY_RATE, RespiratoryRateRecord::class,
                fetch = { query.overnight(RespiratoryRateRecord::class) { listOf(it.reading(zone)) } },
            ) { copy(respiratoryRate = it) },
            step(
                SyncMetric.SPO2, OxygenSaturationRecord::class,
                fetch = { query.overnight(OxygenSaturationRecord::class) { listOf(it.reading(zone)) } },
            ) { copy(spo2 = it) },
            // Some phones cannot store it at all, which is not the same as not sharing it.
            step(
                SyncMetric.SKIN_TEMP, SkinTemperatureRecord::class,
                fetch = { query.overnight(SkinTemperatureRecord::class) { it.readings(zone) } },
            ) { copy(skinTemp = it) }.takeIf { hasSkinTemperature },
            step(SyncMetric.WORKOUTS, ExerciseSessionRecord::class, fetch = query::workouts) { copy(workouts = it) },
            step(
                SyncMetric.STEPS, StepsRecord::class,
                fetch = { query.perDay(StepsRecord.COUNT_TOTAL) { it.toDouble() } },
            ) { copy(steps = it.toInt()) },
            step(
                SyncMetric.DISTANCE, DistanceRecord::class,
                fetch = { query.perDay(DistanceRecord.DISTANCE_TOTAL) { it.inMeters } },
            ) { copy(distanceMeters = it) },
            step(
                SyncMetric.CALORIES, ActiveCaloriesBurnedRecord::class, TotalCaloriesBurnedRecord::class,
                fetch = query::activeCalories,
            ) { copy(activeCalories = it) },
            step(
                SyncMetric.VO2_MAX, Vo2MaxRecord::class,
                fetch = { query.latest(Vo2MaxRecord::class) { it.reading(zone) } },
            ) { copy(vo2Max = it) },
            heartRate(readable(window.heartRateFrom, window.to), window.to),
        )
    }

    /**
     * Without the history permission, Health Connect refuses anything older than 30 days.
     * One day less, because the first night began the evening before.
     */
    private fun readable(from: String, to: String): String =
        if (HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in granted) from else maxOf(from, DayKey.addDays(to, -28))

    private fun <T> step(
        metric: SyncMetric,
        vararg types: KClass<out Record>,
        fetch: suspend () -> Map<String, T>,
        apply: DayRecord.(T) -> DayRecord,
    ) = SyncStep.daily(metric, { ifShared(*types) { fetch() } }, apply)

    private suspend fun <T> ifShared(vararg types: KClass<out Record>, fetch: suspend () -> T): T {
        if (types.none(::isShared)) throw NotSharedException()
        return try {
            fetch()
        } catch (_: SecurityException) {
            throw NotSharedException()
        }
    }

    private fun isShared(type: KClass<out Record>) = HealthPermission.getReadPermission(type) in granted

    private fun heartRate(from: String, to: String) = SyncStep(SyncMetric.HEART_RATE) {
        val days = ifShared(HeartRateRecord::class) {
            val minutes = MinuteAverages()
            reader.forEachPage(HeartRateRecord::class, start(from), end(to)) { it.forEach(minutes::add) }
            minutes.byDay(zone).filterKeys { it in from..to }
        }
        SyncStep.Patch(days.size) { table ->
            table.merge(days) { copy(hrSamples = it) }
            // Days without any samples are done too; don't ask for them again.
            for (key in DayKey.keys(from, to)) {
                if (key in table.days) table.update(key) { it.copy(hrSyncedAt = now) }
            }
        }
    }

    /** Records are found by their start, so one that began the day before has to be asked for too. */
    private fun start(from: String): Instant = checkNotNull(DayKey.startOfDay(from, zone)) - Duration.ofDays(1)

    private fun end(to: String): Instant = checkNotNull(DayKey.startOfDay(DayKey.addDays(to, 1), zone))

    /** The days of one sync. Nights are fetched once and shared by everything measured during sleep. */
    private inner class Query(private val from: String, private val to: String) {
        private val days = DayKey.keys(from, to)
        private val nights = Once {
            sleepByDay(reader.all(SleepSessionRecord::class, start(from), end(to)), zone).filterKeys { it in from..to }
        }

        suspend fun sleep() = nights.get()

        suspend fun <T : Record> overnight(type: KClass<T>, readings: (T) -> List<Reading>): Map<String, Double> {
            val values = reader.all(type, start(from), end(to)).flatMap(readings).filter { it.value > 0 }
            if (values.isEmpty()) return emptyMap()
            val main = if (isShared(SleepSessionRecord::class)) {
                sleep().mapValues { (_, sessions) -> sessions.first { it.isMainSleep } }
            } else {
                emptyMap()
            }
            return overnight(values, main, days, zone)
        }

        suspend fun <T : Record> latest(type: KClass<T>, reading: (T) -> Reading): Map<String, Double> =
            latestPerDay(reader.all(type, start(from), end(to)).map(reading).filter { it.value > 0 })
                .filterKeys { it in from..to }

        suspend fun <T : Any> perDay(
            metric: AggregateMetric<T>,
            number: (T) -> Double,
        ): Map<String, Double> =
            reader.perDay(metric, LocalDate.parse(from), LocalDate.parse(to)).mapValues { number(it.value) }
                .filterValues { it > 0 }

        suspend fun activeCalories(): Map<String, Double> {
            val derived = if (isShared(TotalCaloriesBurnedRecord::class)) {
                val start = checkNotNull(DayKey.startOfDay(from, zone))
                // Hours still to come would count as quiet ones.
                reader.perDayFromHours(TotalCaloriesBurnedRecord.ENERGY_TOTAL, start, minOf(end(to), now)) { hours ->
                    activeCalories(hours.map { it.inKilocalories })
                }
            } else {
                emptyMap()
            }
            val measured = if (isShared(ActiveCaloriesBurnedRecord::class)) {
                perDay(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL) { it.inKilocalories }
            } else {
                emptyMap()
            }
            return derived + measured
        }

        suspend fun workouts(): Map<String, List<Workout>> =
            uniqueWorkouts(reader.all(ExerciseSessionRecord::class, start(from), end(to)))
                .map { it to dayOf(it.startTime, it.startZoneOffset, zone) }
                .filter { (_, day) -> day in from..to }
                .groupBy({ it.second }, { it.first })
                .mapValues { (_, records) -> records.map { it.workout(totals(it)) } }

        private suspend fun totals(record: ExerciseSessionRecord): WorkoutTotals {
            val metrics = setOfNotNull(
                HeartRateRecord.BPM_AVG.takeIf { isShared(HeartRateRecord::class) },
                DistanceRecord.DISTANCE_TOTAL.takeIf { isShared(DistanceRecord::class) },
                ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL.takeIf { isShared(ActiveCaloriesBurnedRecord::class) },
            )
            val result = if (metrics.isEmpty()) null else reader.totals(metrics, record.startTime, record.endTime)
            val calories = result?.get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL) ?: allCalories(record)
            return WorkoutTotals(
                averageHR = result?.get(HeartRateRecord.BPM_AVG)?.toDouble(),
                calories = calories?.inKilocalories,
                distanceMeters = result?.get(DistanceRecord.DISTANCE_TOTAL)?.inMeters,
            )
        }

        /** Asked for alone, because only the origins tell recorded calories from Health Connect's resting estimate. */
        private suspend fun allCalories(record: ExerciseSessionRecord): Energy? {
            if (!isShared(TotalCaloriesBurnedRecord::class)) return null
            val metric = TotalCaloriesBurnedRecord.ENERGY_TOTAL
            val result = reader.totals(setOf(metric), record.startTime, record.endTime)
            return result[metric].takeIf { result.dataOrigins.isNotEmpty() }
        }
    }
}
