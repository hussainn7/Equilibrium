package com.hussainn7.equilibrium.core.data

import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.engine.Brief
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.IsoInstant
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File
import java.io.IOException
import java.time.Instant

/**
 * The small file widgets read. The app writes it after every change; widgets never
 * touch the full history.
 */
@Serializable
data class Snapshot(
    val date: String,
    val updatedAt: IsoInstant,
    val recovery: Int? = null,
    val load: Double,
    val targetLow: Double,
    val targetHigh: Double,
    val state: BalanceState,
    val sleepScore: Double? = null,
    val sleptMinutes: Double? = null,
    val needMinutes: Double? = null,
    val hrv: Double? = null,
    val restingHR: Double? = null,
    val steps: Int? = null,
    val headline: String,
    /** The last seven days, oldest first. */
    val week: List<Point>,
    val isDemo: Boolean,
) {
    @Serializable
    data class Point(val date: String, val recovery: Int? = null, val load: Double? = null, val sleep: Double? = null)

    fun write(directory: File) {
        directory.mkdirs()
        File(directory, FILE_NAME).writeAtomically(EquilibriumJson.encodeToString(this))
    }

    companion object {
        const val FILE_NAME = "snapshot.json"

        fun of(
            summaries: Map<String, DaySummary>,
            today: String,
            brief: Brief,
            isDemo: Boolean,
            now: Instant,
        ): Snapshot? {
            val day = summaries[today] ?: return null
            val night = day.sleep?.takeIf { it.hasData }
            return Snapshot(
                date = today,
                updatedAt = now,
                recovery = day.recovery?.score,
                load = day.load.score,
                targetLow = day.balance.targetLow,
                targetHigh = day.balance.targetHigh,
                state = day.balance.state,
                sleepScore = night?.score,
                sleptMinutes = night?.sleptMinutes,
                needMinutes = night?.needMinutes,
                hrv = day.record.hrv,
                restingHR = day.record.restingHR,
                steps = day.record.steps,
                headline = brief.headline,
                week = DayKey.last(7, today).map { key -> point(key, summaries[key]) },
                isDemo = isDemo,
            )
        }

        private fun point(key: String, day: DaySummary?) =
            Point(key, day?.recovery?.score, day?.load?.score, day?.sleep?.takeIf { it.hasData }?.score)

        fun read(directory: File): Snapshot? = try {
            EquilibriumJson.decodeFromString<Snapshot>(File(directory, FILE_NAME).readText())
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        }
    }
}
