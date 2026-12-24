package com.hussainn7.equilibrium.core.data

import com.hussainn7.equilibrium.core.engine.BalanceEngine
import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.engine.Brief
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.IsoInstant
import com.hussainn7.equilibrium.core.model.Night
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File
import java.io.IOException
import java.time.Instant
import kotlin.math.max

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
    val typicalLoad: Double,
    val state: BalanceState,
    val sleepScore: Double? = null,
    val sleptMinutes: Double? = null,
    val needMinutes: Double? = null,
    val hrv: Double? = null,
    val restingHR: Double? = null,
    val steps: Int? = null,
    val headline: String,
    /** Still learning: how many nights so far, out of `Baseline.RELIABLE_COUNT`. */
    val learningNight: Int? = null,
    /** The main sleep, with its stages. */
    val night: Night? = null,
    /** How much sleep to aim for tonight. */
    val nextNeedMinutes: Double? = null,
    /** The last seven days, oldest first. */
    val week: List<Point>,
    val isDemo: Boolean,
    /** The person prefers words to scores. */
    val hidesScores: Boolean = false,
) {
    @Serializable
    data class Point(
        val date: String,
        val recovery: Int? = null,
        val load: Double? = null,
        val sleep: Double? = null,
        /** That day's range; null without a night. */
        val low: Double? = null,
        val high: Double? = null,
        val state: BalanceState = BalanceState.UNKNOWN,
    )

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
            hidesScores: Boolean = false,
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
                typicalLoad = day.balance.typicalLoad ?: BalanceEngine.DEFAULT_TYPICAL_LOAD,
                state = day.balance.state,
                sleepScore = night?.score,
                sleptMinutes = night?.sleptMinutes,
                needMinutes = night?.needMinutes,
                hrv = day.record.hrv,
                restingHR = day.record.restingHR,
                steps = day.record.steps,
                headline = brief.headline,
                learningNight = day.recovery?.takeIf { it.isCalibrating }?.let { max(1, it.nightsOfData) },
                night = if (night == null) null else day.record.mainSleep?.let(Night::of),
                nextNeedMinutes = day.sleep?.nextNeedMinutes,
                week = DayKey.last(7, today).map { key -> point(key, summaries[key]) },
                isDemo = isDemo,
                hidesScores = hidesScores,
            )
        }

        private fun point(key: String, day: DaySummary?): Point {
            val range = day?.balance?.takeIf { it.state != BalanceState.UNKNOWN }
            return Point(
                date = key,
                recovery = day?.recovery?.score,
                load = day?.load?.score,
                sleep = day?.sleep?.takeIf { it.hasData }?.score,
                low = range?.targetLow,
                high = range?.targetHigh,
                state = range?.state ?: BalanceState.UNKNOWN,
            )
        }

        fun read(directory: File): Snapshot? = try {
            EquilibriumJson.decodeFromString<Snapshot>(File(directory, FILE_NAME).readText())
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        }
    }
}
