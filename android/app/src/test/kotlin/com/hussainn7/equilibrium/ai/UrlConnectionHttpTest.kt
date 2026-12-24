package com.hussainn7.equilibrium.ai

import com.hussainn7.equilibrium.core.ai.AiException
import com.hussainn7.equilibrium.core.ai.AiProblem
import com.hussainn7.equilibrium.core.ai.HttpRequest
import com.hussainn7.equilibrium.core.ai.Provider
import com.hussainn7.equilibrium.core.ai.RemoteClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Test
import java.net.InetAddress
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class UrlConnectionHttpTest {
    private val http = UrlConnectionHttp()

    private fun problem(address: String): AiProblem = runBlocking {
        assertFailsWith<AiException> { RemoteClient(Provider.local(address)!!, credential = null, http).models() }.problem
    }

    @Test
    fun anEmptyAccountIsRecognised() = OneReplyServer("HTTP/1.1 402 Payment Required\n\n{\"error\":{\"message\":\"No credit\"}}").use {
        assertEquals(AiProblem.NO_CREDIT, problem(it.address))
    }

    @Test
    fun redirectsAreNotFollowed() = OneReplyServer("HTTP/1.1 200 OK\n\n{\"data\":[]}").use { elsewhere ->
        OneReplyServer("HTTP/1.1 307 Temporary Redirect\nLocation: ${elsewhere.address}\n\n").use {
            assertEquals(AiProblem.SERVER, problem(it.address))
        }
        assertTrue(elsewhere.requests.isEmpty())
    }

    @Test
    fun requestsDoNotDescribeThePhone() = OneReplyServer("HTTP/1.1 200 OK\n\n{\"data\":[]}").use {
        runBlocking { RemoteClient(Provider.local(it.address)!!, credential = null, http).models() }
        assertTrue("User-Agent: Equilibrium" in it.requests.single())
    }

    @Test
    fun aServerThatIsGoneIsUnreachable() {
        val address = OneReplyServer("").use { it.address }
        assertEquals(AiProblem.UNREACHABLE, problem(address))
    }

    @Test
    fun plainHttpStaysInsideTheHomeNetwork() {
        assertEquals(AiProblem.NOT_PRIVATE, problem("http://8.8.8.8:80"))
        for (address in listOf("127.0.0.1", "::1", "10.0.2.2", "172.16.0.1", "192.168.1.20", "169.254.1.1", "fe80::1", "fd12:3456::1")) {
            assertTrue(UrlConnectionHttp.isPrivate(InetAddress.getByName(address)), address)
        }
        for (address in listOf("8.8.8.8", "172.32.0.1", "192.169.0.1", "2001:4860:4860::8888")) {
            assertFalse(UrlConnectionHttp.isPrivate(InetAddress.getByName(address)), address)
        }
    }

    @Test
    fun cancellingEndsAConnectionThatSaysNothing() = cancels(reply = "") { server, _ ->
        while (server.requests.isEmpty()) delay(10)
    }

    @Test
    fun cancellingEndsAConnectionThatJustOpened() = cancels(reply = "") { _, _ -> yield() }

    @Test
    fun cancellingEndsAStreamThatPauses() = cancels(reply = "HTTP/1.1 200 OK\n\ndata: first\n") { _, firstLine ->
        assertEquals("data: first", firstLine.await())
    }

    private fun cancels(reply: String, once: suspend (OneReplyServer, Deferred<String>) -> Unit) =
        OneReplyServer(reply, staysOpen = true).use { server ->
            runBlocking {
                val firstLine = CompletableDeferred<String>()
                val job = launch(Dispatchers.Default) {
                    http.open(HttpRequest(server.address)) { answer -> answer.lines.forEach(firstLine::complete) }
                }
                withTimeout(5.seconds) {
                    once(server, firstLine)
                    job.cancelAndJoin()
                }
            }
        }
}
