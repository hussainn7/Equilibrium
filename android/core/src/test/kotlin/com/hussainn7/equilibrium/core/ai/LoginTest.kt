package com.hussainn7.equilibrium.core.ai

import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant
import java.util.Base64
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LoginTest {
    private val soon = Instant.now().epochSecond + 60

    private fun idToken(
        issuer: String = "https://auth.openai.com", audience: String = "\"oaiapp_1\"", nonce: String = "n", expiry: Long = soon,
    ): String {
        val claims = """{"iss":"$issuer","aud":$audience,"nonce":"$nonce","exp":$expiry}"""
        return "e30.${Base64.getUrlEncoder().withoutPadding().encodeToString(claims.toByteArray())}.sig"
    }

    private fun isValid(token: String?) = isValidIdToken(token, clientId = "oaiapp_1", nonce = "n")

    /** The example from RFC 7636, appendix B. */
    @Test
    fun challengeFollowsTheStandard() {
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", Pkce("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk").challenge)
        assertEquals(43, Pkce().verifier.length)
    }

    @Test
    fun idTokenHasToBeForThisSignIn() {
        assertTrue(isValid(idToken()))
        assertTrue(isValid(idToken(audience = """["other","oaiapp_1"]""")))
        assertFalse(isValid(idToken(audience = "\"oaiapp_2\"")))
        assertFalse(isValid(idToken(nonce = "other")))
        assertFalse(isValid(idToken(expiry = soon - 600)))
        assertFalse(isValid(idToken(issuer = "https://evil.example")))
        assertFalse(isValid(idToken(issuer = "https://notopenai.com")))
        for (broken in listOf(null, "", "a.b", "a.*.c")) assertFalse(isValid(broken))
    }

    private val attempt = ChatGptAttempt(clientId = null, state = "s", nonce = "n")
    private val callback = mapOf("state" to "s", "code" to "c", "client_id" to "oaiapp_1")

    private fun reply(scope: String = "openid chatgpt.tokens.use.direct", nonce: String = "n") =
        200 to """{"access_token":"a","refresh_token":"r","expires_in":3600,"scope":"$scope","id_token":"${idToken(nonce = nonce)}"}"""

    private suspend fun signIn(
        http: FakeHttp, callback: Map<String, String> = this.callback, attempt: ChatGptAttempt = this.attempt,
    ) = ChatGptLogin(http).exchange(callback, "http://127.0.0.1:1/auth/callback", attempt)

    @Test
    fun chatGptSignInGivesASession() = runTest {
        val http = FakeHttp(reply())
        val session = signIn(http)
        assertEquals("oaiapp_1", session.clientId)
        assertEquals("a" to "r", session.accessToken to session.refreshToken)
        assertFalse(session.expiresSoon())
        assertTrue(session.expiresSoon(Instant.now().plusSeconds(3500)))
        assertTrue("redirect_uri=http%3A%2F%2F127.0.0.1%3A1%2Fauth%2Fcallback" in http.requests.single().body!!)
    }

    @Test
    fun chatGptSignInRefusesWhatDoesNotBelongToIt() = runTest {
        suspend fun problem(sign: suspend () -> Unit) = assertFailsWith<AiException> { sign() }.problem
        assertEquals(AiProblem.SIGN_IN_FAILED, problem { signIn(FakeHttp(), callback + ("state" to "other")) })
        assertEquals(AiProblem.SIGN_IN_CANCELLED, problem { signIn(FakeHttp(), mapOf("state" to "s", "error" to "access_denied")) })
        assertEquals(
            AiProblem.SIGN_IN_FAILED,
            problem { signIn(FakeHttp(), attempt = ChatGptAttempt(clientId = "oaiapp_saved", state = "s", nonce = "n")) },
        )
        assertEquals(AiProblem.NO_PLAN_ACCESS, problem { signIn(FakeHttp(reply(scope = "openid"))) })
        assertEquals(AiProblem.SIGN_IN_FAILED, problem { signIn(FakeHttp(reply(nonce = "other"))) })
        assertEquals(AiProblem.SIGN_IN_FAILED, problem { signIn(FakeHttp(200 to "<html>")) })
        assertEquals(AiProblem.BAD_KEY, problem { signIn(FakeHttp(400 to "{}")) })
    }

    @Test
    fun fieldsKeepAPlus() {
        assertEquals(mapOf("code" to "a+b c/d", "state" to ""), queryFields("/auth/callback?code=a+b%20c%2Fd&state="))
        assertEquals(mapOf("code" to "%zz"), queryFields("/auth/callback?code=%zz"))
    }
}
