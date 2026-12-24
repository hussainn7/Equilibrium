package com.hussainn7.equilibrium.core.model

import kotlinx.serialization.Serializable

@Serializable
data class Workout(
    val id: String,
    val name: String,
    val start: IsoInstant,
    val end: IsoInstant,
    val averageHR: Double? = null,
    val calories: Double? = null,
    val distanceMeters: Double? = null,
    /** 0–100, filled in by `LoadEngine`. */
    val load: Double? = null,
) {
    val durationMinutes: Double get() = minutesBetween(start, end).coerceAtLeast(0.0)
}
