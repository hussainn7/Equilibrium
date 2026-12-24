package com.hussainn7.equilibrium.core.ai

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import java.net.URI
import java.net.URISyntaxException
import java.time.Instant
import java.util.Base64

private const val CLOCK_DRIFT_SECONDS = 60

/**
 * Checks who the token is for and that it answers this very sign-in. The token comes
 * straight from OpenAI over TLS and is not used to identify anyone, so its signature is
 * not checked again (OpenID Connect Core, 3.1.3.7).
 */
internal fun isValidIdToken(token: String?, clientId: String, nonce: String, now: Instant = Instant.now()): Boolean {
    val parts = token.orEmpty().split('.')
    if (parts.size != 3) return false
    val claims = try {
        parseJson(String(Base64.getUrlDecoder().decode(parts[1])))
    } catch (_: IllegalArgumentException) {
        return false
    }
    val expiry = (claims["exp"] as? JsonPrimitive)?.doubleOrNull ?: return false
    val audience = claims["aud"].run { items.mapNotNull { it.string } + listOfNotNull(string) }
    return isFromOpenAi(claims["iss"].string) && expiry > now.epochSecond - CLOCK_DRIFT_SECONDS &&
        clientId in audience && claims["nonce"].string == nonce
}

private fun isFromOpenAi(issuer: String?): Boolean {
    val host = try {
        issuer?.let(::URI)?.host
    } catch (_: URISyntaxException) {
        null
    }
    return host == "openai.com" || host?.endsWith(".openai.com") == true
}
