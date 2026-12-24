package com.hussainn7.equilibrium.core.engine

import com.hussainn7.equilibrium.core.model.rounded
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.min

@Serializable
enum class BalanceState {
    /** Load is below today's range: there is room to do more. */
    @SerialName("room") ROOM,

    /** Load sits inside today's range. */
    @SerialName("balanced") BALANCED,

    /** Load is above today's range. */
    @SerialName("over") OVER,

    /** Not enough data to give a range. */
    @SerialName("unknown") UNKNOWN,
}

@Serializable
enum class LoadTrend {
    @SerialName("easing") EASING,
    @SerialName("steady") STEADY,
    @SerialName("building") BUILDING,
    @SerialName("spiking") SPIKING,
}

data class BalanceResult(
    val state: BalanceState,
    val load: Double,
    /** The range of load to aim for today, on the 0–100 scale. */
    val targetLow: Double,
    val targetHigh: Double,
    /** Average daily load over the last 28 days. */
    val typicalLoad: Double?,
    /** Last 7 days ÷ last 28 days. */
    val weekRatio: Double?,
    val trend: LoadTrend?,
) {
    val target: ClosedFloatingPointRange<Double> get() = targetLow..targetHigh
    val isAboveTypical: Boolean get() = load >= typical
    val isRangeAboveTypical: Boolean get() = targetLow > typical
    val isRangeBelowTypical: Boolean get() = targetHigh < typical

    private val typical: Double get() = typicalLoad ?: BalanceEngine.DEFAULT_TYPICAL_LOAD
}

/**
 * The idea the app is named after: how much you put on your body should follow how
 * well it has recovered. Recovery sets a range for today's load, scaled to what is
 * usual for you.
 */
object BalanceEngine {
    const val DEFAULT_TYPICAL_LOAD = 40.0
    private const val HALF_WIDTH = 9.0

    /**
     * @param recovery today's recovery, 1–99.
     * @param load today's load so far.
     * @param previousLoads loads of the days before today, oldest first; up to 28 are used.
     */
    fun compute(recovery: Int?, load: Double, previousLoads: List<Double>): BalanceResult {
        val month = previousLoads.takeLast(28)
        val typical = if (month.size >= 5) Stats.mean(month) else null

        // The average includes rest days, so a well-recovered day has to allow clearly more
        // than average, and a poor one clearly less.
        val factor = recovery?.let { 0.3 + 1.5 * it / 100 } ?: 1.0
        val center = ((typical ?: DEFAULT_TYPICAL_LOAD) * factor).coerceIn(15.0, 85.0)
        val low = max(5.0, center - HALF_WIDTH)
        val high = min(95.0, center + HALF_WIDTH)

        // Compared as they are shown: a load of 66 is inside a range of 66–84.
        val state = when {
            recovery == null -> BalanceState.UNKNOWN
            load.rounded() < low.rounded() -> BalanceState.ROOM
            load.rounded() > high.rounded() -> BalanceState.OVER
            else -> BalanceState.BALANCED
        }

        val ratio = if (month.size >= 14 && typical != null && typical > 1) {
            Stats.mean(month.takeLast(7)) / typical
        } else {
            null
        }

        return BalanceResult(state, load, low, high, typical, ratio, ratio?.let(::trend))
    }

    private fun trend(ratio: Double): LoadTrend = when {
        ratio > 1.5 -> LoadTrend.SPIKING
        ratio > 1.15 -> LoadTrend.BUILDING
        ratio < 0.8 -> LoadTrend.EASING
        else -> LoadTrend.STEADY
    }
}
