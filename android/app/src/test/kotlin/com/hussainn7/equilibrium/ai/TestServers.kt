package com.hussainn7.equilibrium.ai

import org.junit.Assume.assumeTrue
import java.io.Closeable
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** The address of tools/mock-ai. Tests that need it are skipped when MOCK_AI isn't set. */
fun mockAi(): String {
    val address = System.getenv("MOCK_AI").orEmpty()
    assumeTrue("Start tools/mock-ai and set MOCK_AI to its address", address.isNotEmpty())
    return address
}

/** Someone who follows one of the links on the mock sign-in page. */
class LinkBrowser(var link: String = "Allow") : Browser {
    override val returnUrl = "app://signed-in"
    val pages = mutableListOf<String>()

    override suspend fun show(page: String) {
        pages += page
        val html = open(page).run { inputStream.bufferedReader().readText() }
        val target = Regex("<a href=\"([^\"]+)\">$link</a>").find(html)!!.groupValues[1].replace("&amp;", "&")
        // The link into the app doesn't carry the code.
        assertEquals(returnUrl, open(target).getHeaderField("Location"))
    }

    private fun open(url: String) =
        (URI(url).toURL().openConnection() as HttpURLConnection).apply { instanceFollowRedirects = false }
}

/** Gives every request the same reply and then hangs up, unless it [staysOpen]. */
class OneReplyServer(private val reply: String, private val staysOpen: Boolean = false) : Closeable {
    private val server = ServerSocket(0, 8, InetAddress.getLoopbackAddress())
    private val connections = mutableListOf<Socket>()

    /** The header lines of each request. */
    val requests = CopyOnWriteArrayList<List<String>>()
    val address = "http://127.0.0.1:${server.localPort}"

    private val worker = thread(isDaemon = true) {
        try {
            while (true) serve(server.accept())
        } catch (_: IOException) {
            // Closed.
        }
    }

    private fun serve(connection: Socket) {
        connections += connection
        val lines = connection.getInputStream().bufferedReader()
        requests += generateSequence { lines.readLine() }.takeWhile { it.isNotEmpty() }.toList()
        connection.getOutputStream().write(reply.replace("\n", "\r\n").toByteArray())
        if (!staysOpen) connection.close()
    }

    override fun close() {
        server.close()
        worker.join(5_000)
        assertFalse(worker.isAlive, "A client stopped without closing its connection")
        connections.forEach(Socket::close)
    }
}
