package com.hussainn7.equilibrium.core.ai

/**
 * Opens the person's own assistant app with a prepared question. Show the text
 * first and ask: the link carries health data.
 */
enum class Handoff(val label: String, val company: String, val home: String, private val takesPrompt: Boolean) {
    CHATGPT("ChatGPT", "OpenAI", "https://chatgpt.com/", takesPrompt = true),
    CLAUDE("Claude", "Anthropic", "https://claude.ai/new", takesPrompt = true),

    /** No link with a prepared prompt exists. */
    GEMINI("Gemini", "Google", "https://gemini.google.com/app", takesPrompt = false),
    ;

    /** Null means: copy the prompt, then open [home]. */
    fun url(prompt: String): String? =
        if (takesPrompt && prompt.length <= LONGEST_PROMPT) home.withQuery("q" to prompt) else null

    private companion object {
        /** Longer prompts go through the share sheet or the clipboard. */
        const val LONGEST_PROMPT = 4000
    }
}
