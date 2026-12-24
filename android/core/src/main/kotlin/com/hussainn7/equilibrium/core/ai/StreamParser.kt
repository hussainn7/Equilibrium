package com.hussainn7.equilibrium.core.ai

import kotlinx.serialization.json.JsonElement

/**
 * Reads one line of a server-sent event stream. All three formats put one JSON
 * object on one "data:" line, so event names can be ignored.
 */
internal class StreamParser(private val format: WireFormat) {
    /** The provider said that the answer is complete. */
    var isDone = false
        private set

    /** @return the text this line adds, or null for the many lines without any. */
    fun text(line: String): String? {
        // Skips blanks, "event:" lines and comments such as ": OPENROUTER PROCESSING".
        if (!line.startsWith("data:")) return null
        val payload = line.removePrefix("data:").trim()
        if (payload == "[DONE]") {
            isDone = true
            return null
        }
        val event = parseJson(payload) ?: return null
        return if (format == WireFormat.CHAT_COMPLETIONS) chatText(event) else eventText(event)
    }

    private fun chatText(event: JsonElement): String? {
        if (event["error"] != null) throw providerError(status = 200, event)
        val choice = event["choices"].items.firstOrNull()
        when (choice["finish_reason"].string) {
            "length" -> throw AiException(AiProblem.BROKE_OFF)
            "content_filter" -> throw AiException(AiProblem.REFUSED)
        }
        return choice["delta"]["content"].string?.ifEmpty { null }
    }

    private fun eventText(event: JsonElement): String? {
        when (event["type"].string) {
            // Responses
            "response.output_text.delta" -> return event["delta"].string
            "response.completed" -> isDone = true
            "response.incomplete" -> throw AiException(AiProblem.BROKE_OFF)
            "response.failed" -> throw providerError(status = 200, event["response"])

            // Anthropic; thinking has deltas of its own.
            "content_block_delta" -> return event["delta"].takeIf { it["type"].string == "text_delta" }["text"].string
            "message_delta" -> when (event["delta"]["stop_reason"].string) {
                "refusal" -> throw AiException(AiProblem.REFUSED)
                "max_tokens" -> throw AiException(AiProblem.BROKE_OFF)
            }
            "message_stop" -> isDone = true

            "error" -> throw providerError(status = 200, event)
        }
        return null
    }
}
