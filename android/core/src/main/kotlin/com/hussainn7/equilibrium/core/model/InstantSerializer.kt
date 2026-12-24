package com.hussainn7.equilibrium.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.Instant
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

typealias IsoInstant = @Serializable(InstantSerializer::class) Instant

/** ISO-8601 in whole seconds. The iOS app cannot read fractions of a second. */
object InstantSerializer : KSerializer<Instant> {
    override val descriptor = PrimitiveSerialDescriptor("Instant", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Instant) =
        encoder.encodeString(value.truncatedTo(ChronoUnit.SECONDS).toString())

    override fun deserialize(decoder: Decoder): Instant {
        val text = decoder.decodeString()
        try {
            return Instant.parse(text)
        } catch (e: DateTimeParseException) {
            throw SerializationException("Not a time: $text", e)
        }
    }
}
