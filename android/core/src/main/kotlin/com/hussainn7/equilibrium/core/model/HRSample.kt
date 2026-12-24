package com.hussainn7.equilibrium.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.encoding.decodeStructure
import kotlinx.serialization.encoding.encodeCollection
import java.time.Instant

/**
 * One minute of heart rate. Stored as `[unix seconds, bpm]`, because a month of
 * samples would otherwise make up most of the file and of the launch time.
 */
@Serializable(HRSampleSerializer::class)
data class HRSample(val t: Instant, val bpm: Double)

internal object HRSampleSerializer : KSerializer<HRSample> {
    override val descriptor = SerialDescriptor("HRSample", ListSerializer(Double.serializer()).descriptor)

    override fun serialize(encoder: Encoder, value: HRSample) = encoder.encodeCollection(descriptor, 2) {
        encodeLongElement(descriptor, 0, Math.round(value.t.toEpochMilli() / 1000.0))
        val tenths = Math.round(value.bpm * 10)
        if (tenths % 10 == 0L) {
            encodeLongElement(descriptor, 1, tenths / 10)
        } else {
            encodeDoubleElement(descriptor, 1, tenths / 10.0)
        }
    }

    override fun deserialize(decoder: Decoder): HRSample = decoder.decodeStructure(descriptor) {
        var seconds = 0.0
        var bpm = 0.0
        while (true) {
            when (val index = decodeElementIndex(descriptor)) {
                0 -> seconds = decodeDoubleElement(descriptor, index)
                1 -> bpm = decodeDoubleElement(descriptor, index)
                else -> break
            }
        }
        HRSample(Instant.ofEpochSecond(seconds.toLong()), bpm)
    }
}
