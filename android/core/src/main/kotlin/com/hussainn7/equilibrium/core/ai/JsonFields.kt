package com.hussainn7.equilibrium.core.ai

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

// Servers answer in many shapes, so every step may find nothing instead of failing.

internal fun parseJson(text: String): JsonElement? = try {
    Json.parseToJsonElement(text)
} catch (_: SerializationException) {
    null
}

internal operator fun JsonElement?.get(name: String): JsonElement? = (this as? JsonObject)?.get(name)?.takeIf { it !is JsonNull }

internal val JsonElement?.items: List<JsonElement> get() = (this as? JsonArray).orEmpty()

internal val JsonElement?.string: String? get() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

internal val JsonElement?.boolean: Boolean? get() = (this as? JsonPrimitive)?.booleanOrNull
