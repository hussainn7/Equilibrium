package com.hussainn7.equilibrium.core.ai

import java.io.IOException

/** @param body sent with POST; without one the request is a GET. */
class HttpRequest(val url: String, val headers: Map<String, String> = emptyMap(), val body: String? = null)

/** @param lines arrive one by one while the server is still writing. Reading them blocks. */
class HttpReply(val status: Int, val lines: Sequence<String>) {
    fun text(): String = lines.joinToString("\n")
}

/** The one thing the AI layer needs from the platform to reach a provider. */
interface Http {
    /**
     * Runs [read] on a thread that may block, and closes the connection afterwards or as soon as
     * the caller is cancelled. A missing connection arrives as an [IOException].
     */
    suspend fun <T> open(request: HttpRequest, read: suspend (HttpReply) -> T): T
}

/** Like [Http.open], with words for a connection that fails. */
internal suspend fun <T> Http.call(request: HttpRequest, read: suspend (HttpReply) -> T): T {
    var hasReplied = false
    try {
        return open(request) {
            hasReplied = true
            read(it)
        }
    } catch (e: IOException) {
        throw AiException(if (hasReplied) AiProblem.BROKE_OFF else AiProblem.UNREACHABLE, cause = e)
    }
}
