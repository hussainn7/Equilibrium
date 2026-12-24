package com.hussainn7.equilibrium.core.data

import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

@Serializable
enum class SyncMetric(val label: String) {
    @SerialName("sleep") SLEEP("Sleep"),
    @SerialName("hrv") HRV("HRV"),
    @SerialName("restingHR") RESTING_HR("Resting heart rate"),
    @SerialName("respiratoryRate") RESPIRATORY_RATE("Breathing rate"),
    @SerialName("spo2") SPO2("Blood oxygen"),
    @SerialName("skinTemp") SKIN_TEMP("Skin temperature"),
    @SerialName("workouts") WORKOUTS("Workouts"),
    @SerialName("steps") STEPS("Steps"),
    @SerialName("distance") DISTANCE("Distance"),
    @SerialName("calories") CALORIES("Active calories"),
    @SerialName("vo2Max") VO2_MAX("VO₂ max"),
    @SerialName("heartRate") HEART_RATE("Heart rate"),
    ;

    fun isIn(day: DayRecord): Boolean = when (this) {
        SLEEP -> day.sleepSessions.isNotEmpty()
        HRV -> day.hrv != null
        RESTING_HR -> day.restingHR != null
        RESPIRATORY_RATE -> day.respiratoryRate != null
        SPO2 -> day.spo2 != null
        SKIN_TEMP -> day.skinTemp != null
        WORKOUTS -> day.workouts.isNotEmpty()
        STEPS -> day.steps != null
        DISTANCE -> day.distanceMeters != null
        CALORIES -> day.activeCalories != null
        VO2_MAX -> day.vo2Max != null
        // Only recent days keep every value.
        HEART_RATE -> day.hrSamples.isNotEmpty() || day.zoneMinutes != null
    }
}

/** The person did not share this kind of data. */
class NotSharedException : Exception("Not shared with Equilibrium.")

/** The days being synced. */
class DayTable(days: Map<String, DayRecord>, private val stamp: Instant) {
    private val table = days.toMutableMap()
    val days: Map<String, DayRecord> get() = table

    internal fun update(key: String, change: (DayRecord) -> DayRecord) {
        table[key] = change(table[key] ?: DayRecord(key)).copy(syncedAt = stamp)
    }
}

/** One fetch, plus how its result lands in the table. */
class SyncStep(val metric: SyncMetric, val run: suspend () -> Patch) {
    class Patch(val days: Int, val apply: (DayTable) -> Unit)

    companion object {
        /** The common case: one value per day. [fetch] gets the first and the last day. */
        fun <T> daily(
            metric: SyncMetric,
            window: SyncWindow,
            fetch: suspend (from: String, to: String) -> Map<String, T>,
            apply: DayRecord.(T) -> DayRecord,
        ) = SyncStep(metric) {
            val values = complete(metric, window, fetch)
            Patch(values.size) { table ->
                for ((key, value) in values) table.update(key) { it.apply(value) }
            }
        }

        /** For what people can delete: a day whose last workout is gone gets an empty list. */
        fun <T> lists(
            metric: SyncMetric,
            window: SyncWindow,
            fetch: suspend (from: String, to: String) -> Map<String, List<T>>,
            apply: DayRecord.(List<T>) -> DayRecord,
        ) = SyncStep(metric) {
            val values = complete(metric, window, fetch)
            Patch(values.size) { table ->
                for ((key, value) in values) table.update(key) { it.apply(value) }
                if (window.isNew(metric)) return@Patch
                DayKey.keys(window.from(metric), window.to)
                    .filter { key -> key !in values && table.days[key]?.let(metric::isIn) == true }
                    .forEach { key -> table.update(key) { it.apply(emptyList()) } }
            }
        }

        /**
         * To catch the first night, sources start reading the evening before. What they see of
         * that earlier day is incomplete and must not replace what is stored.
         */
        private suspend fun <T> complete(
            metric: SyncMetric,
            window: SyncWindow,
            fetch: suspend (from: String, to: String) -> Map<String, T>,
        ): Map<String, T> {
            val from = window.from(metric)
            return fetch(from, window.to).filterKeys { it in from..window.to }
        }
    }
}

interface HealthSource {
    fun steps(window: SyncWindow): List<SyncStep>
}
