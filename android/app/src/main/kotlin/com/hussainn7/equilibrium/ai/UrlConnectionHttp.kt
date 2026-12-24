package com.hussainn7.equilibrium.ai

import com.hussainn7.equilibrium.core.ai.AiException
import com.hussainn7.equilibrium.core.ai.AiProblem
import com.hussainn7.equilibrium.core.ai.Http
import com.hussainn7.equilibrium.core.ai.HttpReply
import com.hussainn7.equilibrium.core.ai.HttpRequest
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URI

/** What Android brings along is enough for a few requests a day. */
class UrlConnectionHttp : Http {
    override suspend fun <T> open(request: HttpRequest, read: suspend (HttpReply) -> T): T = withContext(Dispatchers.IO) {
        val url = URI(request.url).toURL()
        // The network security config can't name address ranges, so plain http is limited here.
        if (url.protocol != "https" && !isPrivate(InetAddress.getByName(url.host))) throw AiException(AiProblem.NOT_PRIVATE)
        val connection = url.openConnection() as HttpURLConnection
        // A thread that waits for data doesn't notice a cancelled coroutine. Closing the connection wakes it.
        val closer = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                connection.disconnect()
            }
        }
        try {
            connection.prepare(request)
            connection.connect()
            // Until here there was nothing to close, so a cancellation would have had no effect.
            ensureActive()
            request.body?.let { body -> connection.outputStream.use { it.write(body.toByteArray()) } }
            read(HttpReply(connection.responseCode, connection.lines()))
        } catch (e: Exception) {
            // A closed connection fails in many ways. After a cancellation none of them matters.
            ensureActive()
            throw e
        } finally {
            closer.cancel()
            connection.disconnect()
        }
    }

    private fun HttpURLConnection.prepare(request: HttpRequest) {
        connectTimeout = CONNECT_TIMEOUT_MILLIS
        readTimeout = READ_TIMEOUT_MILLIS
        // No provider redirects, and following one could carry a key to another address.
        instanceFollowRedirects = false
        // Android would add the phone's model.
        setRequestProperty("User-Agent", "Equilibrium")
        request.headers.forEach(::setRequestProperty)
        doOutput = request.body != null
    }

    private fun HttpURLConnection.lines(): Sequence<String> {
        val stream = if (responseCode < HttpURLConnection.HTTP_BAD_REQUEST) inputStream else errorStream
        return stream?.bufferedReader()?.lineSequence().orEmpty()
    }

    internal companion object {
        private const val CONNECT_TIMEOUT_MILLIS = 15_000

        /** A model at home may have to be loaded before it says the first word. */
        private const val READ_TIMEOUT_MILLIS = 60_000

        /** Loopback, link-local, 10/8, 172.16/12, 192.168/16 and fc00::/7. */
        fun isPrivate(address: InetAddress): Boolean =
            address.isLoopbackAddress || address.isLinkLocalAddress || address.isSiteLocalAddress ||
                address.address.run { size == 16 && this[0].toInt() and 0xfe == 0xfc }
    }
}
