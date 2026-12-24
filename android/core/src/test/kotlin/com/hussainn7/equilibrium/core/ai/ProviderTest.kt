package com.hussainn7.equilibrium.core.ai

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProviderTest {
    private fun body(provider: Provider, model: String = "m"): String =
        RemoteClient(provider, "key", FakeHttp()).chatRequest(model, "rules", listOf(ChatMessage.user("Hi"))).body!!

    @Test
    fun requestsHaveWhatEachProviderAsksFor() {
        assertEquals(
            """{"model":"m","stream":true,"messages":[{"role":"system","content":"rules"},{"role":"user","content":"Hi"}],""" +
                """"provider":{"data_collection":"deny","zdr":true}}""",
            body(Provider.openRouter),
        )
        assertEquals(
            """{"model":"m","stream":true,"instructions":"rules","input":[{"role":"user","content":"Hi"}],"store":false,""" +
                """"reasoning":{"effort":"low"}}""",
            body(Provider.chatGpt),
        )
        assertEquals(
            """{"model":"claude-opus-5-5","stream":true,"system":"rules","messages":[{"role":"user","content":"Hi"}],"max_tokens":16000,""" +
                """"output_config":{"effort":"low"},"fallbacks":"default"}""",
            body(Provider.anthropic, "claude-opus-5-5"),
        )
        assertFalse("fallbacks" in body(Provider.anthropic, "claude-haiku-5-5"))
        assertTrue("\"reasoning_effort\":\"none\"" in body(Provider.local("mac.local:1234")!!))
    }

    @Test
    fun keysTravelInTheHeaderOfTheirProvider() {
        fun headers(provider: Provider, key: String?) =
            RemoteClient(provider, key, FakeHttp()).chatRequest("claude-opus-5-5", "", emptyList()).headers
        assertEquals("key", headers(Provider.anthropic, "key")["x-api-key"])
        assertEquals("server-side-fallback-2026-07-01", headers(Provider.anthropic, "key")["anthropic-beta"])
        assertNull(headers(Provider.anthropic, "key")["Authorization"])
        assertEquals("Bearer key", headers(Provider.openAi, "key")["Authorization"])
        assertNull(headers(Provider.openAi, null)["Authorization"])
    }

    @Test
    fun localAddressesComeInManyShapes() {
        fun url(text: String) = Provider.local(text)?.baseUrl
        assertEquals("http://192.168.1.20:11434/v1", url(" 192.168.1.20:11434 "))
        assertEquals("http://mac.local:1234/v1", url("mac.local:1234/v1/"))
        assertEquals("https://my-server.example/api/v1", url("https://my-server.example/api"))
        for (bad in listOf("", "  ", "http://", "two words", "ftp://mac.local")) assertNull(url(bad), bad)
        assertFalse(Provider.local("192.168.1.20:11434")!!.mayLeaveHome)
        assertTrue(Provider.local("https://my-server.example")!!.mayLeaveHome)
    }

    // Reading answers

    private fun read(format: WireFormat, vararg lines: String): Pair<List<String>, Boolean> {
        val parser = StreamParser(format)
        return lines.mapNotNull(parser::text) to parser.isDone
    }

    private fun problem(format: WireFormat, line: String) = assertFailsWith<AiException> { read(format, line) }.run { problem to message }

    @Test
    fun chatCompletionsAreRead() {
        assertEquals(
            listOf("Hi") to true,
            read(
                WireFormat.CHAT_COMPLETIONS, ": OPENROUTER PROCESSING", "", "data: not json",
                """data: {"choices":[{"delta":{"content":"Hi"},"finish_reason":null}],"error":null}""",
                """data: {"choices":[{"delta":{"content":""},"finish_reason":"stop"}]}""", "data: [DONE]",
            ),
        )
        assertEquals(
            AiProblem.BROKE_OFF,
            problem(WireFormat.CHAT_COMPLETIONS, """data: {"choices":[{"delta":{},"finish_reason":"length"}]}""").first,
        )
        assertEquals(AiProblem.SERVER to "Busy", problem(WireFormat.CHAT_COMPLETIONS, """data: {"error":{"code":502,"message":"Busy"}}"""))
    }

    @Test
    fun responsesAreRead() {
        assertEquals(
            listOf("Hi") to true,
            read(
                WireFormat.RESPONSES, "event: response.output_text.delta", """data: {"type":"response.output_text.delta","delta":"Hi"}""",
                """data: {"type":"response.completed","response":{}}""",
            ),
        )
        assertEquals(
            AiProblem.NO_CREDIT,
            problem(WireFormat.RESPONSES, """data: {"type":"response.failed","response":{"error":{"code":"insufficient_quota"}}}""").first,
        )
    }

    @Test
    fun anthropicIsRead() {
        assertEquals(
            listOf("Hi") to true,
            read(
                WireFormat.ANTHROPIC,
                """data: {"type":"content_block_delta","delta":{"type":"thinking_delta","thinking":"x"}}""",
                """data: {"type":"content_block_delta","delta":{"type":"text_delta","text":"Hi"}}""", """data: {"type":"message_stop"}""",
            ),
        )
        assertEquals(
            AiProblem.REFUSED,
            problem(WireFormat.ANTHROPIC, """data: {"type":"message_delta","delta":{"stop_reason":"refusal"}}""").first,
        )
    }

    @Test
    fun errorsAreExplained() {
        fun problem(status: Int, body: String) = providerError(status, parseJson(body)).run { problem to message }
        assertEquals(AiProblem.NO_CREDIT, problem(402, """{"error":{"message":"Insufficient credits","code":402}}""").first)
        assertEquals(AiProblem.NO_CREDIT, problem(429, """{"error":{"code":"insufficient_quota"}}""").first)
        assertEquals(AiProblem.PLAN_LIMIT, problem(429, """{"detail":{"code":"subscription_sharing_usage_limit_exceeded"}}""").first)
        assertEquals(AiProblem.BAD_KEY, problem(400, """[{"error":{"message":"Please pass a valid API key"}}]""").first)
        assertEquals(AiProblem.RATE_LIMITED, problem(529, "").first)
        assertEquals(AiProblem.SERVER to "Not today", problem(403, """{"detail":"Not today"}"""))
        assertEquals(AiProblem.SERVER to "The provider had a problem (503).", problem(503, "<html>"))
    }

    @Test
    fun modelListsAreRead() = runTest {
        suspend fun models(reply: String) = RemoteClient(Provider.chatGpt, "key", FakeHttp(200 to reply)).models()
        assertEquals(
            listOf(AiModel("b", "B")),
            models("""{"models":[{"slug":"a","visibility":"hide"},{"slug":"b","display_name":"B","visibility":"list"}]}"""),
        )
        val effort = """{"data":[{"id":"a","capabilities":{"effort":{"supported":false}}},{"id":"b","capabilities":{"effort":{"supported":true}}}]}"""
        assertEquals(listOf(AiModel("b", "b")), models(effort))
        assertEquals(listOf(AiModel("gemini-helium", "gemini-helium")), models("""{"data":[{"id":"models/gemini-helium"}]}"""))
        val llamaCpp = """{"models":[{"name":"qwen","model":"qwen"}],"object":"list","data":[{"id":"qwen"}]}"""
        assertEquals(listOf(AiModel("qwen", "qwen")), models(llamaCpp))
        assertEquals("gpt-6-luna", Provider.chatGpt.defaultModel(listOf(AiModel("x", "X"), AiModel("gpt-6-luna", "Luna")))?.id)
        assertEquals("x", Provider.chatGpt.defaultModel(listOf(AiModel("x", "X")))?.id)
    }

    @Test
    fun streamThatEndsTooEarlyIsAnError() = runTest {
        val http = FakeHttp(200 to """data: {"choices":[{"delta":{"content":"Hi"}}]}""")
        val e = assertFailsWith<AiException> { RemoteClient(Provider.gemini, "key", http).stream("m", "", emptyList()).toList() }
        assertEquals(AiProblem.BROKE_OFF, e.problem)
    }
}
