package com.hussainn7.equilibrium.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class SleepStage {
    @SerialName("awake") AWAKE,
    @SerialName("light") LIGHT,
    @SerialName("deep") DEEP,
    @SerialName("rem") REM,
    @SerialName("unknown") UNKNOWN,
    ;

    val isAsleep: Boolean get() = this == LIGHT || this == DEEP || this == REM
}

@Serializable
data class StageSpan(val stage: SleepStage, val start: IsoInstant, val end: IsoInstant) {
    val minutes: Double get() = minutesBetween(start, end).coerceAtLeast(0.0)
}

@Serializable
data class SleepSession(
    val id: String,
    val start: IsoInstant,
    val end: IsoInstant,
    val minutesAsleep: Double,
    val minutesAwake: Double,
    val stages: List<StageSpan> = emptyList(),
    val isMainSleep: Boolean = true,
) {
    val minutesInBed: Double get() = minutesBetween(start, end).coerceAtLeast(0.0)

    /** Time asleep as a percentage of time in bed. */
    val efficiency: Double?
        get() = if (minutesInBed > 0) (minutesAsleep / minutesInBed * 100).coerceAtMost(100.0) else null

    val stageMinutes: Map<SleepStage, Double>
        get() = stages.groupingBy { it.stage }.fold(0.0) { sum, span -> sum + span.minutes }
}
