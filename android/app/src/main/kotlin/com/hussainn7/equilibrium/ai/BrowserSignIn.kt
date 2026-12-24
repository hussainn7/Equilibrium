package com.hussainn7.equilibrium.ai

import com.hussainn7.equilibrium.core.ai.AiException
import com.hussainn7.equilibrium.core.ai.AiProblem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

interface Browser {
    /** Opening this link closes the page. */
    val returnUrl: String

    /** Shows a page and returns once it is closed. Closes it when cancelled. */
    suspend fun show(page: String)
}

/** @param address the token request has to repeat it. */
class SignInReply(val address: String, val fields: Map<String, String>)

/**
 * Signs in with providers that send the browser back to 127.0.0.1: opens a port, shows
 * the page, waits for the code and closes both.
 *
 * @param page builds the provider's address from the one to come back to.
 */
suspend fun Browser.signIn(page: (redirect: String) -> String): SignInReply = coroutineScope {
    openReceiver(returnUrl).use { receiver ->
        receiver.listen(this)
        val visit = launch { show(page(receiver.address)) }
        val hasReply = select {
            receiver.callback.onAwait { true }
            visit.onJoin { receiver.callback.isCompleted }
        }
        if (!hasReply) throw AiException(AiProblem.SIGN_IN_CANCELLED)
        // The browser needs a moment to follow the link that closes the page.
        withTimeoutOrNull(1.seconds) { visit.join() }
        visit.cancel()
        SignInReply(receiver.address, receiver.callback.await())
    }
}

private suspend fun openReceiver(returnUrl: String): LoopbackReceiver = try {
    withContext(Dispatchers.IO) { LoopbackReceiver(returnUrl) }
} catch (e: IOException) {
    throw AiException(AiProblem.SIGN_IN_FAILED, cause = e)
}
