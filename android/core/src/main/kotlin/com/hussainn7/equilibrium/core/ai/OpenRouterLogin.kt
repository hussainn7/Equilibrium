package com.hussainn7.equilibrium.core.ai

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** OpenRouter's browser login. It ends with an ordinary API key that belongs to the person. */
class OpenRouterLogin(
    private val http: Http,
    private val page: String = "https://openrouter.ai/auth",
    private val api: String = Provider.openRouter.baseUrl,
) {
    fun authorizeUrl(redirect: String, pkce: Pkce, state: String): String = page.withQuery(
        "callback_url" to redirect,
        "code_challenge" to pkce.challenge,
        "code_challenge_method" to "S256",
        "key_label" to "Equilibrium",
        "limit" to "5", // Suggested spending cap in dollars.
        "state" to state,
    )

    /** @param callback the fields the browser brought back. */
    suspend fun key(callback: Map<String, String>, state: String, pkce: Pkce): String {
        val code = signInCode(callback, state)
        val body = buildJsonObject {
            put("code", code)
            put("code_verifier", pkce.verifier)
            put("code_challenge_method", "S256")
        }
        val request = HttpRequest("$api/auth/keys", mapOf("Content-Type" to "application/json"), body.toString())
        return http.call(request) { reply ->
            parseJson(reply.text())["key"].string.takeIf { reply.status == 200 } ?: throw AiException(AiProblem.SIGN_IN_FAILED)
        }
    }
}

/** An answer with another state belongs to another sign-in. One without a code means "Cancel". */
internal fun signInCode(callback: Map<String, String>, state: String): String {
    if (callback["state"] != state) throw AiException(AiProblem.SIGN_IN_FAILED)
    return callback["code"] ?: throw AiException(AiProblem.SIGN_IN_CANCELLED)
}
