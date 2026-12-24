package com.hussainn7.equilibrium.ai

import com.hussainn7.equilibrium.core.ai.queryFields
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.Closeable
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap

/**
 * Receives one OAuth redirect on 127.0.0.1, then sends the browser on to a link that opens
 * the app, which closes the page. The code never enters that link.
 */
class LoopbackReceiver(private val returnUrl: String) : Closeable {
    // Reachable from this phone only.
    private val server = ServerSocket(0, BACKLOG, InetAddress.getByName(HOST))
    private val connections = ConcurrentHashMap.newKeySet<Socket>()

    val address = "http://$HOST:${server.localPort}$PATH"

    /** The fields the browser brought back. */
    val callback = CompletableDeferred<Map<String, String>>()

    /** Runs until the receiver is closed. */
    fun listen(scope: CoroutineScope): Job = scope.launch(Dispatchers.IO) {
        while (true) {
            val connection = try {
                server.accept()
            } catch (_: IOException) {
                break
            }
            // Browsers open connections they may never use, so none of them may hold up the others.
            launch { serve(connection) }
        }
    }

    override fun close() {
        server.close()
        connections.forEach(Socket::close)
    }

    private fun serve(connection: Socket) {
        connections += connection
        try {
            connection.use { it.getOutputStream().write(reply(it).toByteArray()) }
        } catch (_: IOException) {
            // The browser gave up on this connection and will open another one.
        } finally {
            connections -= connection
        }
    }

    private fun reply(connection: Socket): String {
        val lines = connection.getInputStream().bufferedReader()
        val request = lines.readLine().orEmpty().split(' ')
        // Closing a connection with unread headers can throw away the reply as well.
        do {
            val header = lines.readLine()
        } while (!header.isNullOrEmpty())
        val target = request.getOrNull(1).orEmpty()
        if (request.first() != "GET" || target.substringBefore('?') != PATH) return "HTTP/1.1 404 Not Found\r\n$NO_CONTENT"
        callback.complete(queryFields(target))
        return "HTTP/1.1 302 Found\r\nLocation: $returnUrl\r\nCache-Control: no-store\r\n$NO_CONTENT"
    }

    private companion object {
        const val HOST = "127.0.0.1"
        const val PATH = "/auth/callback"
        const val BACKLOG = 8
        const val NO_CONTENT = "Content-Length: 0\r\nConnection: close\r\n\r\n"
    }
}
