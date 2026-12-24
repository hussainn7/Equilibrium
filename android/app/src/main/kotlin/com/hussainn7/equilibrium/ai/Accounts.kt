package com.hussainn7.equilibrium.ai

import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.core.ai.AiException
import com.hussainn7.equilibrium.core.ai.AiModel
import com.hussainn7.equilibrium.core.ai.AiProblem
import com.hussainn7.equilibrium.core.ai.ChatGptAttempt
import com.hussainn7.equilibrium.core.ai.ChatGptSession
import com.hussainn7.equilibrium.core.ai.Http
import com.hussainn7.equilibrium.core.ai.Pkce
import com.hussainn7.equilibrium.core.ai.RemoteClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.util.UUID

/** The person's keys and sign-ins, and the clients that use them. */
class Accounts(
    private val secrets: SecretStore,
    private val store: AssistantStore,
    private val http: Http,
    private val browser: Browser,
    private val scope: CoroutineScope,
    private val endpoints: Endpoints,
) {
    /** Held while secrets change, so that a token refresh can't bring back a sign-in that was just removed. */
    private val lock = Mutex()

    suspend fun connected(): Set<AiChoice> = secrets { AiChoice.entries.filterTo(HashSet()) { read(it.name) != null } }

    suspend fun signInToOpenRouter() {
        val login = endpoints.openRouterLogin(http)
        val pkce = Pkce()
        val state = UUID.randomUUID().toString()
        val reply = browser.signIn { login.authorizeUrl(it, pkce, state) }
        val key = login.key(reply.fields, state, pkce)
        secrets { write(AiChoice.OPENROUTER.name, key) }
    }

    suspend fun signInToChatGpt() {
        val login = endpoints.chatGptLogin(http)
        store.update { it.copy(hostId = it.hostId ?: "urn:uuid:${UUID.randomUUID()}") }
        val memory = store.load()
        val attempt = ChatGptAttempt(
            clientId = memory.chatGptClientId, state = UUID.randomUUID().toString(), nonce = UUID.randomUUID().toString(),
        )
        val reply = browser.signIn { login.authorizeUrl(it, attempt, memory.hostId.orEmpty()) }
        val session = login.exchange(reply.fields, reply.address, attempt)
        store.update { it.copy(chatGptClientId = session.clientId) }
        secrets { write(AiChoice.CHATGPT.name, Json.encodeToString(session)) }
    }

    /** Asks the provider for its models first, so a wrong key is noticed right away. */
    suspend fun addKey(choice: AiChoice, typed: String): List<AiModel> {
        val key = typed.trim()
        // Anything else can't be part of a header, and no provider uses it.
        if (key.isEmpty() || key.any { it !in '!'..'~' }) throw AiException(AiProblem.BAD_KEY)
        val models = client(choice, key).models()
        secrets { write(choice.name, key) }
        return models
    }

    suspend fun remove(choice: AiChoice) = secrets { delete(choice.name) }

    suspend fun removeAll() = secrets { AiChoice.entries.forEach { delete(it.name) } }

    suspend fun client(choice: AiChoice): RemoteClient {
        val credential = if (choice == AiChoice.CHATGPT) chatGptToken() else secrets { read(choice.name) }
        return client(choice, credential ?: throw AiException(AiProblem.NOT_CONNECTED))
    }

    private fun client(choice: AiChoice, credential: String): RemoteClient {
        val provider = endpoints.provider(choice) ?: throw AiException(AiProblem.NOT_CONNECTED)
        return RemoteClient(provider, credential, http)
    }

    /**
     * Each refresh makes the token before it useless. That is why there is only ever one at a
     * time, and why it goes on when someone taps Stop: a lost reply would end the sign-in.
     */
    private suspend fun chatGptToken(): String? = scope.async {
        secrets {
            val session = read(AiChoice.CHATGPT.name)?.let(::chatGptSession) ?: return@secrets null
            if (!session.expiresSoon()) return@secrets session.accessToken
            val fresh = endpoints.chatGptLogin(http).refresh(session)
            write(AiChoice.CHATGPT.name, Json.encodeToString(fresh))
            fresh.accessToken
        }
    }.await()

    private fun chatGptSession(text: String): ChatGptSession? = try {
        Json.decodeFromString(text)
    } catch (_: SerializationException) {
        null
    }

    private suspend fun <T> secrets(work: suspend SecretStore.() -> T): T =
        lock.withLock { withContext(Dispatchers.IO) { secrets.work() } }
}
