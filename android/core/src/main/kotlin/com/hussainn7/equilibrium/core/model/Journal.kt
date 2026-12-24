package com.hussainn7.equilibrium.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class JournalFactor {
    @SerialName("alcohol") ALCOHOL,
    @SerialName("lateCaffeine") LATE_CAFFEINE,
    @SerialName("lateMeal") LATE_MEAL,
    @SerialName("stress") STRESS,
    @SerialName("sick") SICK,
    @SerialName("screens") SCREENS,
    @SerialName("travel") TRAVEL,
    @SerialName("sauna") SAUNA,
    @SerialName("meditation") MEDITATION,
}

/** What happened the evening and day *before* waking up on [date]. */
@Serializable
data class JournalEntry(
    val date: String,
    val factors: Set<JournalFactor> = emptySet(),
    val note: String? = null,
)
