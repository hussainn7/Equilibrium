package com.hussainn7.equilibrium.core.ai

import java.net.MalformedURLException
import java.net.URI
import java.net.URISyntaxException

/** Three wire formats cover every provider we support. */
enum class WireFormat {
    /** OpenRouter, Gemini, Ollama, LM Studio, llama.cpp, vLLM. */
    CHAT_COMPLETIONS,

    /** OpenAI key and ChatGPT plan. */
    RESPONSES,
    ANTHROPIC,
}

data class Provider(
    val id: String,
    val format: WireFormat,
    val baseUrl: String,
    /** Tried in order against the live model list. */
    val preferredModels: List<String>,
) {
    /** The model used when none was picked. */
    fun defaultModel(available: List<AiModel>): AiModel? =
        preferredModels.firstNotNullOfOrNull { id -> available.firstOrNull { it.id == id } } ?: available.firstOrNull()

    /** Plain http only works at home, but an https address may lie anywhere, so the person is asked first. */
    val mayLeaveHome: Boolean get() = id != LOCAL_ID || baseUrl.startsWith("https", ignoreCase = true)

    companion object {
        internal const val LOCAL_ID = "local"

        val openRouter = Provider(
            "openrouter", WireFormat.CHAT_COMPLETIONS, "https://openrouter.ai/api/v1",
            listOf("~openai/gpt-luna-latest", "~anthropic/claude-haiku-latest"),
        )
        val openAi = Provider("openai", WireFormat.RESPONSES, "https://api.openai.com/v1", listOf("gpt-6-luna"))

        /** Same endpoint, but the token comes from "Continue with ChatGPT". */
        val chatGpt = Provider("chatgpt", WireFormat.RESPONSES, "https://api.openai.com/v1", listOf("gpt-6-luna", "gpt-6.2-sol"))
        val anthropic = Provider(
            "anthropic", WireFormat.ANTHROPIC, "https://api.anthropic.com/v1",
            listOf("claude-opus-5-5", "claude-sonnet-5-5", "claude-haiku-5-5"),
        )
        val gemini = Provider(
            "gemini", WireFormat.CHAT_COMPLETIONS, "https://generativelanguage.googleapis.com/v1beta/openai",
            listOf("gemini-3.5-flash-lite", "gemini-helium"),
        )

        /**
         * A model on the person's own computer. Accepts "mac.local:1234", "192.168.1.20:11434"
         * and full addresses; null for anything else.
         */
        fun local(address: String): Provider? {
            val typed = address.trim().ifEmpty { return null }
            val full = (if ("://" in typed) typed else "http://$typed").trimEnd('/').removeSuffix("/v1") + "/v1"
            val isValid = try {
                URI(full).toURL().run { host.isNotEmpty() && protocol in setOf("http", "https") }
            } catch (_: URISyntaxException) {
                false
            } catch (_: MalformedURLException) {
                false
            }
            return if (isValid) Provider(LOCAL_ID, WireFormat.CHAT_COMPLETIONS, full, emptyList()) else null
        }
    }
}

data class AiModel(val id: String, val name: String)
