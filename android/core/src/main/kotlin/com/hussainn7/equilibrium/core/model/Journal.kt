package com.hussainn7.equilibrium.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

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

/** Skips factors that only a newer version knows, and keeps the rest of the entry. */
private object KnownFactors : KSerializer<Set<JournalFactor>> {
    private val names = ListSerializer(String.serializer())
    private val byName = JournalFactor.entries.associateBy { JournalFactor.serializer().descriptor.getElementName(it.ordinal) }

    override val descriptor = SerialDescriptor("KnownFactors", names.descriptor)

    override fun serialize(encoder: Encoder, value: Set<JournalFactor>) =
        SetSerializer(JournalFactor.serializer()).serialize(encoder, value)

    override fun deserialize(decoder: Decoder): Set<JournalFactor> = names.deserialize(decoder).mapNotNull(byName::get).toSet()
}

/** What happened the evening and day *before* waking up on [date]. */
@Serializable
data class JournalEntry(
    val date: String,
    @Serializable(KnownFactors::class)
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
