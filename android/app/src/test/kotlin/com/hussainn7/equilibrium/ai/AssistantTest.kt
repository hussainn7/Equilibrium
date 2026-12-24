package com.hussainn7.equilibrium.ai

import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.core.ai.AiException
import com.hussainn7.equilibrium.core.ai.AiProblem
import com.hussainn7.equilibrium.core.ai.AiSettings
import com.hussainn7.equilibrium.core.ai.Exchange
import com.hussainn7.equilibrium.core.ai.OnDeviceStatus
import com.hussainn7.equilibrium.core.ai.RuleAnswers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class AssistantTest {
    @get:Rule
    val folder = TemporaryFolder()

    private class PhoneModel : OnDeviceModel {
        var status = OnDeviceStatus.READY
        var download: Flow<Float> = flowOf(0.5f, 1f)
        val prompts = mutableListOf<String>()
        val answers = ArrayDeque<Flow<String>>()

        override suspend fun status() = status
        override fun download() = download
        override fun answer(system: String, prompt: String): Flow<String> {
            prompts += prompt
            return answers.removeFirst()
        }
    }

    private val phone = PhoneModel()
    private val http = UrlConnectionHttp()
    private val key = SecretStoreTest.newKey()
    private val secrets by lazy { SecretStore(File(folder.root, "secrets")) { key } }

    // A second store on the same file is only allowed once the first one is gone, so tests share it.
    private val store by lazy { AssistantStore(File(folder.root, "assistant.json")) }

    private fun assistant(mock: String? = null): Assistant {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val accounts = Accounts(secrets, store, http, LinkBrowser(), scope, Endpoints(mock))
        return Assistant(store, accounts, phone, http, scope)
    }

    private fun Assistant.until(condition: (AssistantState) -> Boolean): AssistantState =
        runBlocking { withTimeout(10.seconds) { state.first(condition) } }

    /** Asks and waits for the end of the answer. */
    private fun Assistant.answerTo(question: String): Exchange {
        ask(question, TestDay.context)
        return until { it.exchanges.last().state != Exchange.State.Writing }.exchanges.last()
    }

    private val Exchange.problem get() = (state as? Exchange.State.Failed)?.problem
    private val good = "Your recovery is ${TestDay.score}."

    // On this phone

    @Test
    fun theFixedQuestionsNeedNoModel() {
        phone.status = OnDeviceStatus.NOT_SUPPORTED
        val assistant = assistant()
        assertEquals(AiChoice.OFF, assistant.until { it.onDevice != OnDeviceStatus.CHECKING }.writer)
        for (question in RuleAnswers.Question.entries) assistant.ask(question, TestDay.summary, TestDay.history, hour = 12, hidesScores = false)
        val exchanges = assistant.state.value.exchanges
        assertEquals(RuleAnswers.Question.entries.map { it.text }, exchanges.map { it.question })
        assertTrue(exchanges.all { it.state == Exchange.State.Done && it.answer.isNotEmpty() && it.source == null })
        assertEquals(AiProblem.NOT_CONNECTED, assistant.answerTo("How am I?").problem)
        assistant.clear()
        assertEquals(emptyList(), assistant.state.value.exchanges)
    }

    @Test
    fun aFollowUpKnowsTheAnswerBefore() {
        val assistant = assistant()
        assistant.until { it.isReady }
        phone.answers += listOf(flowOf("Your recovery ", "is ${TestDay.score}."), flowOf("Because you slept well."))
        val first = assistant.answerTo(" How am I? ")
        assertEquals(good to AiChoice.ON_DEVICE, first.answer to first.source)
        assertEquals(Exchange.State.Done, assistant.answerTo("Why?").state)
        assertTrue(good !in phone.prompts[0])
        assertTrue(phone.prompts[1].startsWith("How am I?\n\n$good\n\n"))
    }

    @Test
    fun aCheckedSentenceStaysAfterStop() {
        val assistant = assistant()
        assistant.until { it.isReady }
        phone.answers += List(2) {
            flow {
                emit("$good It is 98765")
                awaitCancellation()
            }
        }
        assistant.ask("First", TestDay.context)
        assistant.until { it.exchanges.last().answer.isNotEmpty() }
        assistant.ask("Second", TestDay.context)
        assistant.until { it.exchanges.last().answer.isNotEmpty() }
        assistant.stop()
        val exchanges = assistant.state.value.exchanges
        assertEquals(listOf(AiProblem.STOPPED, AiProblem.STOPPED), exchanges.map { it.problem })
        assertEquals(listOf(good, good), exchanges.map { it.answer })
    }

    @Test
    fun theModelCanBeDownloaded() = runBlocking<Unit> {
        phone.status = OnDeviceStatus.CAN_DOWNLOAD
        phone.download = flow { throw AiException(AiProblem.NO_SPACE) }
        val assistant = assistant()
        assistant.until { it.onDevice == OnDeviceStatus.CAN_DOWNLOAD }
        assistant.downloadModel().join()
        assertEquals(ConnectFailure(AiChoice.ON_DEVICE, AiProblem.NO_SPACE, AiProblem.NO_SPACE.message), assistant.state.value.failure)

        val finish = CompletableDeferred<Unit>()
        phone.download = flow {
            emit(0.5f)
            finish.await()
        }
        val download = assistant.downloadModel()
        assistant.until { it.downloadProgress == 0.5f }
        assertEquals(download, assistant.downloadModel())
        phone.status = OnDeviceStatus.READY
        finish.complete(Unit)
        assertNull(assistant.until { it.isReady && it.downloadProgress == null }.failure)
    }

    // Words for Today

    @Test
    fun anExplanationIsWrittenOnce() = runBlocking {
        phone.answers += flowOf(good)
        assertEquals(good, assistant().readyExplanation())
        assertEquals(good, assistant().readyExplanation())
        assertEquals(1, phone.prompts.size)
    }

    @Test
    fun theRulesKeepTheirWordsWhenTheModelFails() = runBlocking {
        val assistant = assistant()
        phone.answers += List(2) { flowOf("It is 98765.") }
        assertNull(assistant.readyExplanation())
        assertNull(assistant.readyExplanation(), "not asked again")
        assertEquals(2, phone.prompts.size)
        assistant.erase()
        phone.answers += flowOf("Rest well. ".repeat(40))
        assertNull(assistant.readyExplanation())
        assertNull(assistant.readyExplanation())
        assertEquals(3, phone.prompts.size)
        assistant.erase()
        assistant.updateSettings { it.copy(writesBrief = false) }.join()
        assertNull(assistant.readyExplanation())
        assertEquals(3, phone.prompts.size)
    }

    @Test
    fun anExplanationIsNotKeptAfterErasing() = runBlocking {
        val assistant = assistant()
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        phone.answers += flow {
            started.complete(Unit)
            finish.await()
            emit(good)
        }
        val explanation = async(Dispatchers.Default) { assistant.readyExplanation() }
        started.await()
        assistant.erase()
        finish.complete(Unit)
        explanation.await()
        assertEquals(AssistantMemory(), store.load())
    }

    private suspend fun Assistant.readyExplanation(): String? {
        state.first { it.isReady }
        return explanation(TestDay.summary, TestDay.context)
    }

    // Over real connections

    @Test
    fun aKeyIsCheckedAndSendingNumbersNeedsConsent() = runBlocking {
        val assistant = assistant(mockAi())
        assistant.connect(AiChoice.ANTHROPIC, "wrong").join()
        assertEquals(AiProblem.BAD_KEY, assistant.state.value.failure?.problem)
        assertEquals(AiSettings(), assistant.state.value.settings)

        assistant.connect(AiChoice.ANTHROPIC, " test-key\n").join()
        val connected = assistant.state.value
        assertNull(connected.failure)
        assertNull(connected.connecting)
        assertEquals(AiChoice.ANTHROPIC, connected.settings.choice)
        assertEquals(2, connected.models.size)
        assertEquals(AiProblem.NEEDS_CONSENT, assistant.answerTo("How am I?").problem)
        assertNull(assistant.explanation(TestDay.summary, TestDay.context))

        assistant.allow(AiChoice.ANTHROPIC).join()
        assertTrue(assistant.answerTo("How am I?").answer.startsWith(good))
        assertTrue(assistant.explanation(TestDay.summary, TestDay.context)!!.startsWith(good))
    }

    @Test
    fun onlyAnswersThatMatchTheDayAreShown() = runBlocking {
        val assistant = assistant(mockAi())
        assistant.connect(AiChoice.GEMINI, "test-key").join()
        assistant.allow(AiChoice.GEMINI).join()
        val corrected = assistant.answerTo("Please invent something")
        assertEquals(Exchange.State.Done, corrected.state)
        assertFalse("4321" in corrected.answer)
        for ((question, problem) in mapOf("stubborn" to AiProblem.UNRELIABLE, "cut" to AiProblem.BROKE_OFF, "decline" to AiProblem.REFUSED)) {
            val failed = assistant.answerTo(question)
            assertEquals("" to problem, failed.answer to failed.problem)
        }
    }

    @Test
    fun signInsSurviveARestartAndCanBeUndone() = runBlocking<Unit> {
        val mock = mockAi()
        assistant(mock).run {
            signIn(AiChoice.OPENROUTER).join()
            signIn(AiChoice.CHATGPT).join()
            allow(AiChoice.CHATGPT).join()
        }
        val assistant = assistant(mock)
        assistant.until { it.isReady }
        assertEquals(setOf(AiChoice.OPENROUTER, AiChoice.CHATGPT), assistant.state.value.connected)
        assertTrue(assistant.answerTo("How am I?").answer.startsWith(good))
        assertEquals(AiProblem.PLAN_LIMIT, assistant.answerTo("limit").problem)
        assertEquals(OnDeviceStatus.CHECKING, assistant.state.value.onDevice)

        assistant.disconnect(AiChoice.CHATGPT).join()
        val state = assistant.state.value
        assertEquals(AiSettings(), state.settings)
        assertEquals(setOf(AiChoice.OPENROUTER), state.connected)
        assertNull(secrets.read(AiChoice.CHATGPT.name))
        assistant.until { it.onDevice == OnDeviceStatus.READY }
    }

    @Test
    fun erasingForgetsEverything() = runBlocking {
        val assistant = assistant(mockAi())
        assistant.connect(AiChoice.OPENAI, "test-key").join()
        assistant.allow(AiChoice.OPENAI).join()
        assistant.answerTo("How am I?")
        assistant.erase()
        assertEquals(AssistantState(onDevice = assistant.state.value.onDevice), assistant.state.value)
        assertEquals(AssistantMemory(), store.load())
        assertEquals(emptyList(), File(folder.root, "secrets").list()?.toList())
    }

    @Test
    fun anAddressThatMayLieAnywhereNeedsConsent() {
        val away = AssistantState(
            AiSettings(choice = AiChoice.LOCAL, localAddress = "https://my-server.example"),
            connected = setOf(AiChoice.LOCAL),
        )
        assertTrue(away.needsConsent(AiChoice.LOCAL))
        assertFalse(away.isReady)
        assertTrue(away.copy(settings = away.settings.copy(consented = setOf(AiChoice.LOCAL))).isReady)
    }

    @Test
    fun aComputerAtHomeNeedsNoConsent() = OneReplyServer("HTTP/1.1 200 OK\n\n{\"data\":[{\"id\":\"small-model\"}]}").use { server ->
        runBlocking {
            val assistant = assistant()
            assistant.connectLocal("not an address").join()
            assertEquals(AiProblem.BAD_ADDRESS, assistant.state.value.failure?.problem)
            assistant.connectLocal(" ${server.address.removePrefix("http://")} ").join()
            assertTrue(assistant.state.value.isReady)
            assertEquals(listOf("small-model"), assistant.state.value.models.map { it.id })
            assistant.disconnect(AiChoice.LOCAL).join()
            assertEquals(AiSettings(), assistant.state.value.settings)
        }
    }
}
