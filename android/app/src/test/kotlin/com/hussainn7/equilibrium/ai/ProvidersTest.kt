package com.hussainn7.equilibrium.ai

import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.core.ai.AiException
import com.hussainn7.equilibrium.core.ai.AiProblem
import com.hussainn7.equilibrium.core.ai.ChatMessage
import com.hussainn7.equilibrium.core.ai.Prompts
import com.hussainn7.equilibrium.core.ai.RemoteClient
import com.hussainn7.equilibrium.core.ai.checkedAnswer
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Every provider that takes a key, over a real connection to tools/mock-ai. */
class ProvidersTest {
    private val context = TestDay.context
    private val choices = listOf(AiChoice.OPENROUTER, AiChoice.OPENAI, AiChoice.ANTHROPIC, AiChoice.GEMINI)

    private lateinit var endpoints: Endpoints

    @Before
    fun findTheMock() {
        endpoints = Endpoints(mockAi())
    }

    private fun client(choice: AiChoice, key: String = "test-key") =
        RemoteClient(endpoints.provider(choice)!!, key, UrlConnectionHttp())

    private suspend fun RemoteClient.pieces(question: String): List<String> {
        val model = provider.defaultModel(models())!!.id
        return stream(model, Prompts.system, listOf(ChatMessage.user(Prompts.question(question, context)))).toList()
    }

    private fun problems(work: suspend (AiChoice) -> Unit): List<AiProblem> =
        choices.map { choice -> assertFailsWith<AiException>(choice.label) { runBlocking { work(choice) } }.problem }

    @Test
    fun everyProviderStreamsAnAnswer() = runBlocking {
        for (choice in choices) {
            val pieces = client(choice).pieces("How am I?")
            assertTrue(pieces.size > 3, choice.label)
            assertTrue(pieces.joinToString("").startsWith("Your recovery is ${TestDay.score}."), choice.label)
        }
    }

    @Test
    fun problemsGetTheirName() {
        assertEquals(List(4) { AiProblem.BAD_KEY }, problems { client(it, key = "wrong").models() })
        assertEquals(List(4) { AiProblem.BROKE_OFF }, problems { client(it).pieces("cut") })
        assertEquals(List(4) { AiProblem.RATE_LIMITED }, problems { client(it).pieces("limit") })
        // OpenAI ends the answer with its own words.
        val refused = choices.map { if (it == AiChoice.OPENAI) AiProblem.SERVER else AiProblem.REFUSED }
        assertEquals(refused, problems { client(it).pieces("decline") })
        assertEquals(
            List(4) { AiProblem.MODEL_NOT_FOUND },
            problems { client(it).stream("gone", Prompts.system, listOf(ChatMessage.user("Hi"))).toList() },
        )
    }

    @Test
    fun inventedNumbersGetOneMoreTry() {
        suspend fun answer(choice: AiChoice, question: String): String {
            val client = client(choice)
            val model = client.provider.defaultModel(client.models())!!.id
            val messages = listOf(ChatMessage.user(Prompts.question(question, context)))
            return checkedAnswer(messages, listOf(context.rendered())) { client.stream(model, Prompts.system, it) }
        }
        for (choice in choices) assertTrue("4321" !in runBlocking { answer(choice, "invent") }, choice.label)
        assertEquals(List(4) { AiProblem.UNRELIABLE }, problems { answer(it, "stubborn") })
    }
}
