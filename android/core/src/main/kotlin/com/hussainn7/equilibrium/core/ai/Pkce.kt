package com.hussainn7.equilibrium.core.ai

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** Proves that whoever redeems a sign-in code is the one who asked for it. */
class Pkce(val verifier: String = base64Url(ByteArray(32).also(SecureRandom()::nextBytes))) {
    val challenge: String = base64Url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
}

private fun base64Url(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
