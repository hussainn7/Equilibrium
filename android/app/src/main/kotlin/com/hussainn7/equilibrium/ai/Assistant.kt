package com.hussainn7.equilibrium.ai

import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.core.ai.AiException
import com.hussainn7.equilibrium.core.ai.AiModel
import com.hussainn7.equilibrium.core.ai.AiProblem
import com.hussainn7.equilibrium.core.ai.AiSettings
import com.hussainn7.equilibrium.core.ai.ChatMessage
import com.hussainn7.equilibrium.core.ai.DailyContext
import com.hussainn7.equilibrium.core.ai.Exchange
import com.hussainn7.equilibrium.core.ai.Http
import com.hussainn7.equilibrium.core.ai.OnDeviceStatus
import com.hussainn7.equilibrium.core.ai.Prompts
import com.hussainn7.equilibrium.core.ai.Provider
import com.hussainn7.equilibrium.core.ai.RemoteClient
import com.hussainn7.equilibrium.core.ai.RuleAnswers
import com.hussainn7.equilibrium.core.ai.checkedAnswer
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.model.DayKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Puts words to the numbers. A model may only phrase what the app computed: every answer
 * is checked before it is shown, and the rules step in when there is no model.
 *
 * Actions return at once and keep running when the screen that started them is gone.
 * What comes of them is in [state].
 */
class Assistant(
    private val store: AssistantStore,
    private val accounts: Accounts,
    private val onDevice: OnDeviceModel,
    private val http: Http,
    /** Needs a supervisor job and a background dispatcher. */
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(AssistantState())
    val state: StateFlow<AssistantState> = _state.asStateFlow()

    private var downloadJob: Job? = null
    private var connectJob: Job? = null
    private var answerJob: Job? = null

    /** Goes up with [erase], so that an explanation still being written isn't stored afterwards. */
    @Volatile
    private var erasures = 0

    private val loading = scope.launch {
        val settings = store.load().settings
        val local = setOfNotNull(AiChoice.LOCAL.takeIf { settings.localAddress.isNotEmpty() })
        val connected = accounts.connected() + local
        _state.update { it.copy(settings = settings, connected = connected) }
        checkPhoneIfWanted()
    }

    // Settings

    fun updateSettings(change: (AiSettings) -> AiSettings): Job = whenLoaded { applySettings(change) }

    /** The person agrees to send their numbers to the company behind this choice. */
    fun allow(choice: AiChoice): Job = updateSettings { it.copy(consented = it.consented + choice) }

    /** Looks again whether this phone has a model. Call it when a screen shows the answer. */
    fun refreshStatus(): Job = scope.launch {
        val status = onDevice.status()
        _state.update { it.copy(onDevice = status) }
    }

    // Connecting

    /** Fetches the model for this phone. Ask first, because it is large. */
    @Synchronized
    fun downloadModel(): Job = downloadJob?.takeIf { it.isActive } ?: scope.launch {
        _state.update { it.copy(downloadProgress = 0f) }
        try {
            reportingFailure(AiChoice.ON_DEVICE) {
                onDevice.download().collect { progress -> _state.update { it.copy(downloadProgress = progress) } }
            }
        } finally {
            _state.update { it.copy(downloadProgress = null) }
            refreshStatus()
        }
    }.also { downloadJob = it }

    /** For [AiChoice.CHATGPT] and [AiChoice.OPENROUTER]. Shows the provider's page on top of the app. */
    fun signIn(choice: AiChoice): Job = connecting(choice) {
        if (choice == AiChoice.CHATGPT) accounts.signInToChatGpt() else accounts.signInToOpenRouter()
        connected(choice)
    }

    /** For choices that take a key. */
    fun connect(choice: AiChoice, key: String): Job = connecting(choice) {
        connected(choice, accounts.addKey(choice, key))
    }

    /** @param address "192.168.1.20:11434", "mac.local:1234" or a full address. */
    fun connectLocal(address: String): Job = connecting(AiChoice.LOCAL) {
        val models = localClient(address).models()
        // Permission was for the address before.
        applySettings { it.copy(localAddress = address.trim(), consented = it.consented - AiChoice.LOCAL) }
        connected(AiChoice.LOCAL, models)
    }

    fun disconnect(choice: AiChoice): Job = whenLoaded {
        _state.update { it.copy(connected = it.connected - choice) }
        applySettings {
            it.copy(
                choice = if (it.choice == choice) AiChoice.ON_DEVICE else it.choice,
                consented = it.consented - choice,
                localAddress = if (choice == AiChoice.LOCAL) "" else it.localAddress,
            )
        }
        accounts.remove(choice)
    }

    /** Fills [AssistantState.models] for the chosen provider. They stay empty when it doesn't answer. */
    suspend fun loadModels() {
        loading.join()
        val choice = _state.value.settings.choice
        if (choice !in _state.value.connected) return
        try {
            show(client(choice).models(), choice)
        } catch (_: AiException) {
            // The screen offers to try again.
        }
    }

    // Words for Today

    /**
     * Better wording for the explanation on Today, or null to keep the rules' text.
     * Written once per day and state, so opening the app again costs nothing.
     */
    suspend fun explanation(day: DaySummary, context: DailyContext): String? {
        loading.join()
        val now = _state.value
        val recovery = day.recovery
        if (!now.settings.writesBrief || !now.isReady || recovery == null || recovery.isCalibrating) return null
        val style = if (context.hidesScores) "words" else "scores"
        val choice = now.settings.choice
        val key = listOf(day.date, recovery.score, day.balance.state, choice, now.settings.models[choice].orEmpty(), style)
            .joinToString("|")
        store.load().briefs[key]?.let { return it.ifEmpty { null } }
        val before = erasures
        val answer = try {
            checkedAnswer(listOf(ChatMessage.user(Prompts.brief(context))), listOf(context.rendered())) { ask(it) }
        } catch (e: AiException) {
            if (e.problem != AiProblem.UNRELIABLE) return null
            ""
        }
        // A failure is remembered as empty, so that nobody pays for it again.
        val text = answer.takeIf { it.length < LONGEST_EXPLANATION }.orEmpty()
        val oldest = DayKey.addDays(day.date, -3)
        store.update { memory ->
            if (erasures == before) memory.copy(briefs = memory.briefs.filterKeys { it > oldest } + (key to text)) else memory
        }
        return text.ifEmpty { null }
    }

    // Questions

    /** The fixed questions. Answered by rules, so they work on every phone. */
    fun ask(question: RuleAnswers.Question, day: DaySummary, history: List<DaySummary>, hour: Int, hidesScores: Boolean) {
        val answer = RuleAnswers.answer(question, day, history, hour, hidesScores)
        add(Exchange(day.date, question.text, answer, Exchange.State.Done))
    }

    /** A question in the person's own words. Ends the answer that is still being written. */
    @Synchronized
    fun ask(question: String, context: DailyContext) {
        val words = question.trim()
        if (words.isEmpty()) return
        stop()
        val now = _state.value
        val last = now.exchanges.lastOrNull { it.state == Exchange.State.Done && it.day == context.date }
        val exchange = Exchange(context.date, words, source = now.settings.choice)
        add(exchange)

        val earlier = last?.let { listOf(ChatMessage.user(it.question), ChatMessage.assistant(it.answer)) }.orEmpty()
        val messages = earlier + ChatMessage.user(Prompts.question(words, context))
        val sources = listOfNotNull(context.rendered(includeDays = true), words, last?.answer)
        answerJob = scope.launch { answer(exchange.id, messages, sources) }
    }

    /** Shows at once, even if closing the connection takes a moment. */
    @Synchronized
    fun stop() {
        answerJob?.cancel()
        _state.value.exchanges.forEach { fail(it.id, AiException(AiProblem.STOPPED)) }
    }

    fun clear() {
        stop()
        _state.update { it.copy(exchanges = emptyList()) }
    }

    /** Forgets everything: keys, sign-ins, settings, questions and answers. */
    suspend fun erase() {
        loading.join()
        erasures++
        stop()
        connectJob?.cancelAndJoin()
        accounts.removeAll()
        store.update { AssistantMemory() }
        _state.update { AssistantState(onDevice = it.onDevice) }
        checkPhoneIfWanted()
    }

    // Changing

    /** Runs at once when everything is loaded, so that quick changes stay in order. */
    private fun whenLoaded(action: suspend () -> Unit): Job = scope.launch(start = CoroutineStart.UNDISPATCHED) {
        loading.join()
        action()
    }

    private suspend fun applySettings(change: (AiSettings) -> AiSettings) {
        _state.update {
            val new = change(it.settings)
            // Another provider has other models.
            it.copy(settings = new, models = if (new.choice == it.settings.choice) it.models else emptyList())
        }
        checkPhoneIfWanted()
        store.update { it.copy(settings = _state.value.settings) }
    }

    /** Google's library reports to Google when it is used, so it is left alone until someone wants its model. */
    private fun checkPhoneIfWanted() {
        val now = _state.value
        if (now.settings.choice == AiChoice.ON_DEVICE && now.onDevice == OnDeviceStatus.CHECKING) refreshStatus()
    }

    /** One at a time; joins the one that is already running. */
    @Synchronized
    private fun connecting(choice: AiChoice, work: suspend () -> Unit): Job =
        connectJob?.takeIf { it.isActive } ?: scope.launch {
            loading.join()
            _state.update { it.copy(connecting = choice) }
            try {
                reportingFailure(choice, work)
            } finally {
                _state.update { it.copy(connecting = null) }
            }
        }.also { connectJob = it }

    private suspend fun reportingFailure(choice: AiChoice, work: suspend () -> Unit) {
        _state.update { it.copy(failure = null) }
        try {
            work()
        } catch (e: AiException) {
            // Whoever closed the page knows why.
            if (e.problem == AiProblem.SIGN_IN_CANCELLED) return
            _state.update { it.copy(failure = ConnectFailure(choice, e.problem, e.message)) }
        }
    }

    private suspend fun connected(choice: AiChoice, models: List<AiModel> = emptyList()) {
        _state.update { it.copy(connected = it.connected + choice) }
        applySettings { it.copy(choice = choice) }
        show(models, choice)
    }

    private fun show(models: List<AiModel>, choice: AiChoice) =
        _state.update { if (it.settings.choice == choice) it.copy(models = models) else it }

    private fun add(exchange: Exchange) = _state.update { it.copy(exchanges = it.exchanges + exchange) }

    /** Only while the answer is being written, so that nothing arrives after Stop. */
    private fun change(id: String, change: (Exchange) -> Exchange) = _state.update { state ->
        state.copy(exchanges = state.exchanges.map { if (it.id == id && it.state == Exchange.State.Writing) change(it) else it })
    }

    private fun fail(id: String, error: AiException) =
        change(id) { it.copy(state = Exchange.State.Failed(error.problem, error.message)) }

    // Generating

    private suspend fun answer(id: String, messages: List<ChatMessage>, sources: List<String>) {
        try {
            val text = checkedAnswer(messages, sources, onText = { ready -> change(id) { it.copy(answer = ready) } }) { ask(it) }
            change(id) { it.copy(answer = text, state = Exchange.State.Done) }
        } catch (e: AiException) {
            change(id) { it.copy(answer = "") }
            fail(id, e)
        }
    }

    /** The answer piece by piece, whichever model writes it. */
    private suspend fun ask(messages: List<ChatMessage>): Flow<String> {
        loading.join()
        val now = _state.value
        val choice = now.settings.choice
        if (!now.isReady) throw AiException(if (now.needsConsent(choice)) AiProblem.NEEDS_CONSENT else AiProblem.NOT_CONNECTED)
        if (choice == AiChoice.ON_DEVICE) return onDevice.answer(Prompts.system, messages.joinToString("\n\n") { it.text })
        val client = client(choice)
        return client.stream(model(choice, client), Prompts.system, messages)
    }

    private suspend fun client(choice: AiChoice): RemoteClient =
        if (choice == AiChoice.LOCAL) localClient(_state.value.settings.localAddress) else accounts.client(choice)

    private fun localClient(address: String): RemoteClient {
        val provider = Provider.local(address) ?: throw AiException(AiProblem.BAD_ADDRESS)
        return RemoteClient(provider, credential = null, http)
    }

    private suspend fun model(choice: AiChoice, client: RemoteClient): String {
        val now = _state.value
        now.settings.models[choice]?.let { return it }
        val available = now.models.ifEmpty { client.models().also { show(it, choice) } }
        return client.provider.defaultModel(available)?.id ?: throw AiException(AiProblem.MODEL_NOT_FOUND)
    }

    private companion object {
        /** More would push the rest of Today down. */
        const val LONGEST_EXPLANATION = 320
    }
}
