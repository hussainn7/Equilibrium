package com.hussainn7.equilibrium.core.ai

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** @param credential null for a local server without a key. */
class RemoteClient(val provider: Provider, private val credential: String?, private val http: Http) {
    // Answers

    /** Emits the answer piece by piece. */
    fun stream(model: String, system: String, messages: List<ChatMessage>): Flow<String> = channelFlow {
        http.call(chatRequest(model, system, messages)) { reply ->
            if (reply.status != 200) throw providerError(reply.status, parseJson(reply.text()))
            val parser = StreamParser(provider.format)
            for (line in reply.lines) {
                parser.text(line)?.let { send(it) }
                if (parser.isDone) break
            }
            if (!parser.isDone) throw AiException(AiProblem.BROKE_OFF)
        }
    }

    /** No temperature anywhere: Anthropic and the ChatGPT plan reject it. */
    internal fun chatRequest(model: String, system: String, messages: List<ChatMessage>): HttpRequest {
        val turns = messages.map { turn(it.role.key, it.text) }
        // When a safety filter declines by mistake, another Claude model answers instead.
        val hasFallbacks = provider.format == WireFormat.ANTHROPIC && FALLBACK_MODELS.any(model::startsWith)
        val body = buildJsonObject {
            put("model", model)
            put("stream", true)
            when (provider.format) {
                WireFormat.CHAT_COMPLETIONS -> putChat(system, turns)
                WireFormat.RESPONSES -> putResponses(system, turns)
                WireFormat.ANTHROPIC -> putAnthropic(system, turns)
            }
            if (hasFallbacks) put("fallbacks", "default")
        }
        val path = when (provider.format) {
            WireFormat.CHAT_COMPLETIONS -> "chat/completions"
            WireFormat.RESPONSES -> "responses"
            WireFormat.ANTHROPIC -> "messages"
        }
        return request(path, body.toString()) {
            put("Content-Type", "application/json")
            put("Accept", "text/event-stream")
            // A compressed stream would arrive in lumps.
            put("Accept-Encoding", "identity")
            if (hasFallbacks) put("anthropic-beta", "server-side-fallback-2026-07-01")
        }
    }

    private fun JsonObjectBuilder.putChat(system: String, turns: List<JsonObject>) {
        put("messages", JsonArray(listOf(turn("system", system)) + turns))
        if (provider.id == Provider.openRouter.id) {
            // Only endpoints that neither train on nor store the text.
            putJsonObject("provider") {
                put("data_collection", "deny")
                put("zdr", true)
            }
        }
        if (provider.id == Provider.LOCAL_ID) {
            // Small thinking models otherwise spend the whole window on thoughts.
            put("reasoning_effort", "none")
        }
    }

    private fun JsonObjectBuilder.putResponses(system: String, turns: List<JsonObject>) {
        put("instructions", system)
        put("input", JsonArray(turns))
        put("store", false)
        putJsonObject("reasoning") { put("effort", "low") }
    }

    private fun JsonObjectBuilder.putAnthropic(system: String, turns: List<JsonObject>) {
        put("system", system)
        put("messages", JsonArray(turns))
        put("max_tokens", 16_000) // Includes thinking.
        putJsonObject("output_config") { put("effort", "low") }
    }

    private fun turn(role: String, text: String) = buildJsonObject {
        put("role", role)
        put("content", text)
    }

    // Models

    /** The live list, so ids in the app cannot go stale. */
    suspend fun models(): List<AiModel> {
        val path = if (provider.format == WireFormat.ANTHROPIC) "models?limit=1000" else "models"
        return http.call(request(path)) { reply ->
            val body = parseJson(reply.text())
            if (reply.status != 200) throw providerError(reply.status, body)
            models(body)
        }
    }

    private fun request(path: String, body: String? = null, headers: MutableMap<String, String>.() -> Unit = {}) = HttpRequest(
        url = "${provider.baseUrl}/$path",
        headers = buildMap {
            if (provider.format == WireFormat.ANTHROPIC) {
                put("anthropic-version", "2026-10-21")
                credential?.let { put("x-api-key", it) }
            } else {
                credential?.let { put("Authorization", "Bearer $it") }
            }
            headers()
        },
        body = body,
    )

    internal companion object {
        private val FALLBACK_MODELS = listOf("claude-opus-5", "claude-sonnet-5-5", "claude-fable-5")

        /**
         * The ChatGPT plan lists "models" with slugs, everyone else "data" with ids.
         * llama.cpp sends both, and its "models" have neither.
         */
        fun models(body: JsonElement?): List<AiModel> =
            listOf("models", "data").firstNotNullOfOrNull { key -> body[key].items.mapNotNull(::model).ifEmpty { null } }.orEmpty()

        private fun model(item: JsonElement): AiModel? {
            val visibility = item["visibility"].string
            if (visibility != null && visibility != "list") return null
            // Every request to Claude sets an effort, which its oldest models reject.
            if (item["capabilities"]["effort"]["supported"].boolean == false) return null
            val id = (item["slug"] ?: item["id"]).string?.removePrefix("models/") ?: return null // Gemini adds the prefix.
            return AiModel(id, (item["display_name"] ?: item["name"]).string ?: id)
        }
    }
}
