package com.hussainn7.equilibrium.core.ai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Who writes the words. The scores never depend on this. */
@Serializable
enum class AiChoice(
    val label: String,
    /** How it is paid for, in a few words. */
    val detail: String,
    /** The company named when asking for permission. */
    val company: String = label,
    /** Null for the phone itself, a computer at home and the rules. */
    val provider: Provider? = null,
    /** Where to make a key, for the choices that take one. */
    val keyPage: String? = null,
) {
    @SerialName("onDevice")
    ON_DEVICE("On this phone", "Free, and your numbers stay here"),

    @SerialName("chatGPT")
    CHATGPT("ChatGPT plan", "Uses the plan you already pay for", "OpenAI", Provider.chatGpt),

    @SerialName("openRouter")
    OPENROUTER("OpenRouter", "Sign in, no key to paste", "OpenRouter and the model you pick", Provider.openRouter),

    @SerialName("anthropic")
    ANTHROPIC("Claude", "Your own API key", "Anthropic", Provider.anthropic, "https://platform.claude.com/settings/keys"),

    @SerialName("openAI")
    OPENAI("OpenAI", "Your own API key", "OpenAI", Provider.openAi, "https://platform.openai.com/api-keys"),

    @SerialName("gemini")
    GEMINI("Gemini", "Your own API key", "Google", Provider.gemini, "https://aistudio.google.com/apikey"),

    @SerialName("local")
    LOCAL("My computer", "Ollama, LM Studio and others"),

    @SerialName("off")
    OFF("No AI", "Written by simple rules"),
    ;

    val sendsDataToCompany: Boolean get() = provider != null
    val takesKey: Boolean get() = keyPage != null
}
