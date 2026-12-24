package com.hussainn7.equilibrium.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class JournalFactor(val label: String) {
    @SerialName("alcohol") ALCOHOL("Alcohol"),
    @SerialName("lateCaffeine") LATE_CAFFEINE("Late caffeine"),
    @SerialName("lateMeal") LATE_MEAL("Late meal"),
    @SerialName("stress") STRESS("Stress"),
    @SerialName("sick") SICK("Feeling unwell"),
    @SerialName("screens") SCREENS("Screens in bed"),
    @SerialName("travel") TRAVEL("Travel"),
    @SerialName("sauna") SAUNA("Sauna"),
    @SerialName("meditation") MEDITATION("Meditation"),
    ;

    /** For the middle of a sentence. */
    val words: String get() = label.lowercase()
}

/** What happened the evening and day *before* waking up on [date]. */
@Serializable
data class JournalEntry(
    val date: String,
    val factors: Set<JournalFactor> = emptySet(),
    val note: String? = null,
) {
    /** Answered, and nothing was different. */
    val isNothing: Boolean get() = factors.isEmpty() && note.isNullOrBlank()

    /** One tap on a chip; null when that takes the last answer back. */
    fun toggled(factor: JournalFactor): JournalEntry? {
        val isOn = factor in factors
        val next = copy(factors = if (isOn) factors - factor else factors + factor)
        return next.takeUnless { isOn && it.isNothing }
    }
}
