package com.hussainn7.equilibrium.core.ai

import kotlinx.serialization.json.JsonElement

private const val LONGEST_MESSAGE = 300

/** Finds out what a provider means by its error, whichever shape it has. */
internal fun providerError(status: Int, body: JsonElement?): AiException {
    val root = body.items.firstOrNull() ?: body // Gemini wraps errors in a list.
    val error = root["error"]
    val code = error["code"].string ?: root["detail"]["code"].string
    val message = (error["message"] ?: root["detail"] ?: error).string.orEmpty()
    val problem = when {
        code == "subscription_sharing_usage_limit_exceeded" || code == "subscription_sharing_usage_unavailable" -> AiProblem.PLAN_LIMIT
        code == "insufficient_quota" || status == 402 -> AiProblem.NO_CREDIT
        status == 401 -> AiProblem.BAD_KEY
        status == 400 && message.contains("api key", ignoreCase = true) -> AiProblem.BAD_KEY // Gemini
        status == 404 -> AiProblem.MODEL_NOT_FOUND
        status == 429 || status == 529 -> AiProblem.RATE_LIMITED
        else -> {
            val words = message.take(LONGEST_MESSAGE).ifEmpty { "The provider had a problem ($status)." }
            return AiException(AiProblem.SERVER, words)
        }
    }
    return AiException(problem)
}
