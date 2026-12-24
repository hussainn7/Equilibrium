package com.hussainn7.equilibrium.core.ai

/** Gives prepared replies, each with a status and a body, and remembers what was asked. */
class FakeHttp(vararg replies: Pair<Int, String>) : Http {
    private val replies = ArrayDeque(replies.toList())
    val requests = mutableListOf<HttpRequest>()

    override suspend fun <T> open(request: HttpRequest, read: suspend (HttpReply) -> T): T {
        requests += request
        val (status, body) = replies.removeFirst()
        return read(HttpReply(status, body.lineSequence()))
    }
}
