package com.hussainn7.equilibrium.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.ZoneId

/**
 * Two ways to express HRV. Their numbers differ, so they never share a baseline.
 * Fitbit and Health Connect use RMSSD; Apple Watch has long used SDNN.
 */
@Serializable
enum class HRVKind {
    @SerialName("rmssd") RMSSD,
    @SerialName("sdnn") SDNN,
}

/**
 * Everything known about one calendar day. Overnight values (HRV, breathing,
 * SpO₂, skin temperature) belong to the day you wake up on.
 */
@Serializable
data class DayRecord(
    val date: String,

    // Overnight
    /** Milliseconds. */
    val hrv: Double? = null,
    val hrvKind: HRVKind? = null,
    val restingHR: Double? = null,
    val respiratoryRate: Double? = null,
    val spo2: Double? = null,
    /** Skin temperature in °C. Only the difference from your normal means anything. */
    val skinTemp: Double? = null,

    // Activity
    val steps: Int? = null,
    val distanceMeters: Double? = null,
    val activeCalories: Double? = null,
    val vo2Max: Double? = null,

    val sleepSessions: List<SleepSession> = emptyList(),
    val workouts: List<Workout> = emptyList(),
    val hrSamples: List<HRSample> = emptyList(),
    /** Minutes per heart rate zone, kept when the samples of an old day are dropped. */
    val zoneMinutes: List<Double>? = null,

    val syncedAt: IsoInstant? = null,
    val hrSyncedAt: IsoInstant? = null,
) {
    /** The flagged main sleep, otherwise the longest session. */
    val mainSleep: SleepSession?
        get() = sleepSessions.firstOrNull { it.isMainSleep } ?: sleepSessions.maxByOrNull { it.minutesAsleep }

    val naps: List<SleepSession>
        get() {
            val main = mainSleep ?: return emptyList()
            return sleepSessions.filter { it.id != main.id }
        }

    /** Heart rate for a day is final once it was fetched after that day ended. */
    fun isHeartRateFinal(zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val fetched = hrSyncedAt ?: return false
        val start = DayKey.startOfDay(date, zone) ?: return false
        return fetched >= start + Duration.ofHours(24)
    }
}
