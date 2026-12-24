package com.hussainn7.equilibrium.core.data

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
}

/** The person did not share this kind of data. */
class NotSharedException : Exception("Not shared with Equilibrium.")

/** The days being synced. Updates outside the window are dropped. */
class DayTable(days: Map<String, DayRecord>, private val window: SyncWindow, private val stamp: Instant) {
    private val table = days.toMutableMap()
    val days: Map<String, DayRecord> get() = table

    fun update(key: String, change: (DayRecord) -> DayRecord) {
        if (key < minOf(window.from, window.heartRateFrom) || key > window.to) return
        table[key] = change(table[key] ?: DayRecord(key)).copy(syncedAt = stamp)
    }

    fun <T> merge(values: Map<String, T>, change: DayRecord.(T) -> DayRecord) {
        for ((key, value) in values) update(key) { it.change(value) }
    }

    /**
     * To catch the first night, sources start reading the evening before. What they see of
     * that earlier day is incomplete and must not replace what is stored.
     */
    internal fun <T> mergeComplete(values: Map<String, T>, change: DayRecord.(T) -> DayRecord) =
        merge(values.filterKeys { it >= window.from }, change)
}

/** One fetch, plus how its result lands in the table. */
class SyncStep(val metric: SyncMetric, val run: suspend () -> Patch) {
    class Patch(val days: Int, val apply: (DayTable) -> Unit)

    companion object {
        /** The common case: one value per day. */
        fun <T> daily(
            metric: SyncMetric,
            fetch: suspend () -> Map<String, T>,
            apply: DayRecord.(T) -> DayRecord,
        ) = SyncStep(metric) {
            val values = fetch()
            Patch(values.size) { it.mergeComplete(values, apply) }
        }
    }
}

interface HealthSource {
    fun steps(window: SyncWindow): List<SyncStep>
}
