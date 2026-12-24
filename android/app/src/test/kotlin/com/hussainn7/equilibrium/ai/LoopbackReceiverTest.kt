package com.hussainn7.equilibrium.ai

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.Socket
import java.net.URI
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LoopbackReceiverTest {
    private val receiver = LoopbackReceiver("app://signed-in")
    private val port = URI(receiver.address).port

    private fun connect() = Socket(InetAddress.getLoopbackAddress(), port)

    private fun reply(request: String): String = connect().use {
        it.getOutputStream().write("$request\r\nHost: 127.0.0.1\r\n\r\n".toByteArray())
        it.getInputStream().readBytes().decodeToString()
    }

    @Test
    fun onlyTheRedirectCounts() = runBlocking {
        val listening = receiver.listen(CoroutineScope(Dispatchers.Default))
        connect().use { // Browsers open connections ahead of time and leave them unused.
            for (request in listOf("GET /favicon.ico HTTP/1.1", "POST /auth/callback?code=1 HTTP/1.1", "nonsense")) {
                assertTrue(reply(request).startsWith("HTTP/1.1 404 "), request)
            }
            assertFalse(receiver.callback.isCompleted)
            val answer = reply("GET /auth/callback?code=secret&state=a%20b HTTP/1.1")
            assertTrue("\r\nLocation: app://signed-in\r\n" in answer)
            assertFalse("secret" in answer)
            assertEquals(mapOf("code" to "secret", "state" to "a b"), receiver.callback.await())
            receiver.close()
            // Also ends when a connection is still open.
            listening.join()
        }
        assertFailsWith<IOException> { connect() }
        Unit
    }
}
