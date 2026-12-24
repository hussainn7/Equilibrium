package com.hussainn7.equilibrium.core.ai

import com.hussainn7.equilibrium.core.model.IsoInstant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.time.Duration
import java.time.Instant

@Serializable
data class ChatGptSession(
    val clientId: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: IsoInstant,
) {
    fun expiresSoon(now: Instant = Instant.now()): Boolean = Duration.between(now, expiresAt) < Duration.ofMinutes(2)
}

/** What one sign-in has to remember between opening the page and getting the answer. */
class ChatGptAttempt(
    /** The id OpenAI issued at the first sign-in, if there was one. */
    val clientId: String?,
    val state: String,
    val nonce: String,
    val pkce: Pkce = Pkce(),
)

/**
 * OpenAI's sign-in for open-source apps: the person's ChatGPT plan pays for the requests.
 * https://developers.openai.com/siwc/token-sharing-open-source
 */
class ChatGptLogin(
    private val http: Http,
    private val page: String = "https://auth.openai.com/api/accounts/authorize",
    private val tokenUrl: String = "https://auth.openai.com/api/accounts/oauth/token",
) {
    /** @param hostId "urn:uuid:…", created once per installation and kept. */
    fun authorizeUrl(redirect: String, attempt: ChatGptAttempt, hostId: String): String {
        val fields = mutableListOf(
            "client_id" to (attempt.clientId ?: "dynamic_agent_client"),
            "ext_agent_host_id" to hostId,
            "response_type" to "code",
            "redirect_uri" to redirect,
            "scope" to "openid profile email offline_access resource.invoke $PLAN_SCOPE",
            "resource" to RESOURCE,
            "state" to attempt.state,
            "nonce" to attempt.nonce,
            "code_challenge_method" to "S256",
            "code_challenge" to attempt.pkce.challenge,
        )
        if (attempt.clientId == null) fields += "agent_name_hint" to "Equilibrium"
        return page.withQuery(*fields.toTypedArray())
    }

    /** @param callback the fields the browser brought back to [redirect]. */
    suspend fun exchange(callback: Map<String, String>, redirect: String, attempt: ChatGptAttempt): ChatGptSession {
        val code = signInCode(callback, attempt.state)
        // A new registration returns its own client id. A saved one must not change.
        val returned = callback["client_id"]
        val clientId = attempt.clientId ?: returned ?: throw AiException(AiProblem.SIGN_IN_FAILED)
        if (returned != null && returned != clientId) throw AiException(AiProblem.SIGN_IN_FAILED)
        val reply = token(
            "grant_type" to "authorization_code",
            "client_id" to clientId,
            "code" to code,
            "code_verifier" to attempt.pkce.verifier,
            "redirect_uri" to redirect,
            "resource" to RESOURCE,
        )
        if (PLAN_SCOPE !in reply.scope.orEmpty().split(' ')) throw AiException(AiProblem.NO_PLAN_ACCESS)
        if (reply.refreshToken == null || !isValidIdToken(reply.idToken, clientId, attempt.nonce)) {
            throw AiException(AiProblem.SIGN_IN_FAILED)
        }
        return reply.session(clientId, reply.refreshToken)
    }

    /** Refresh tokens rotate, so never run two refreshes at the same time. */
    suspend fun refresh(old: ChatGptSession): ChatGptSession {
        val reply = token(
            "grant_type" to "refresh_token",
            "client_id" to old.clientId,
            "refresh_token" to old.refreshToken,
            "resource" to RESOURCE,
        )
        return reply.session(old.clientId, reply.refreshToken ?: old.refreshToken)
    }

    @Serializable
    private class Reply(
        @SerialName("access_token") val accessToken: String,
        @SerialName("refresh_token") val refreshToken: String? = null,
        @SerialName("id_token") val idToken: String? = null,
        @SerialName("expires_in") val expiresIn: Double,
        val scope: String? = null,
    ) {
        fun session(clientId: String, refreshToken: String) =
            ChatGptSession(clientId, accessToken, refreshToken, Instant.now().plusSeconds(expiresIn.toLong()))
    }

    private suspend fun token(vararg form: Pair<String, String>): Reply {
        val headers = mapOf("Content-Type" to "application/x-www-form-urlencoded")
        return http.call(HttpRequest(tokenUrl, headers, formEncoded(form.toList()))) { reply ->
            when (reply.status) {
                200 -> decode(reply.text())
                400, 401 -> throw AiException(AiProblem.BAD_KEY)
                else -> throw providerError(reply.status, body = null)
            }
        }
    }

    private fun decode(text: String): Reply = try {
        json.decodeFromString(text)
    } catch (e: SerializationException) {
        throw AiException(AiProblem.SIGN_IN_FAILED, cause = e)
    }

    private companion object {
        const val RESOURCE = "https://api.openai.com/v1"
        const val PLAN_SCOPE = "chatgpt.tokens.use.direct"
        val json = Json { ignoreUnknownKeys = true }
    }
}
