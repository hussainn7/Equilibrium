package com.hussainn7.equilibrium.core.ai

import com.hussainn7.equilibrium.core.data.DemoData
import com.hussainn7.equilibrium.core.engine.Analyzer
import com.hussainn7.equilibrium.core.engine.RecoveryEngine
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.JournalFactor
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AnswerTest {
    private val days = Analyzer.run(
        DemoData.generate(count = 60, now = DayKey.startOfDay("2026-06-17")!!.plusSeconds(15 * 3600)).days,
    ).values.toList()
    private val day = days.last()
    private val context = DailyContextBuilder.build(day, days.dropLast(1), setOf(JournalFactor.LATE_MEAL))

    @Test
    fun contextIsSmallAndHoldsNoSamples() {
        val text = context.rendered(includeDays = true)
        assertTrue(text.length < 1500)
        assertTrue("recovery: ${day.recovery!!.score} of 100" in text)
        assertTrue("journal: late meal" in text)
        assertEquals(7, context.days.size)
    }

    @Test
    fun halvesAreRoundedAsOnIos() {
        assertEquals(listOf("58", "60", "14.2"), listOf(58.5 to 0, 59.5 to 0, 14.25 to 1).map { (v, d) -> DailyContextBuilder.number(v, d) })
    }

    /** Low oxygen costs points outside the weighted parts; "why" has to mention them. */
    @Test
    fun explanationAddsUpToTheScore() {
        val result = RecoveryEngine.compute(day.record.copy(spo2 = 89.0), days.dropLast(1).map { it.record }, sleepScore = 80.0)!!
        assertEquals(7, RecoveryExplainer.extraLoss(result))
    }

    @Test
    fun numbersOfAnySizeAndScriptAreChecked() {
        fun unknown(text: String) = (OutputValidator.check(text, sources = listOf("41")) as? OutputCheck.UnknownNumbers)?.numbers
        assertEquals(listOf("99999999999999999999"), unknown("It is 99999999999999999999."))
        assertEquals(listOf("42"), unknown("It is ٤٢."))
    }

    @Test
    fun gateShowsOnlyFinishedCheckedSentences() {
        val gate = AnswerGate(listOf("recovery: 41 of 100, breathing 14.5"))
        assertNull(gate.feed("Your recovery is 4"))
        assertNull(gate.feed("Your recovery is 41."))
        assertEquals("Your recovery is 41.", gate.feed("Your recovery is 41. Breathing was 14.5 and"))
        assertNull(gate.feed("Your recovery is 41. Breathing was 99. And more"))
        assertEquals(OutputCheck.UnknownNumbers(listOf("99")), gate.finish("Your recovery is 41. Breathing was 99."))
    }

    @Test
    fun failedAnswerGetsOneMoreTry() = runTest {
        val shown = mutableListOf<String>()
        val asked = mutableListOf<List<ChatMessage>>()
        val replies = ArrayDeque(listOf(listOf("You slept ", "well. It was", " 99 hours."), listOf("You slept 41 minutes. ", "Rest.")))
        val answer = checkedAnswer(listOf(ChatMessage.user("?")), listOf("slept 41"), { shown += it }) {
            asked += it
            replies.removeFirst().asFlow()
        }
        assertEquals("You slept 41 minutes. Rest.", answer)
        assertEquals(listOf("You slept well.", "You slept 41 minutes."), shown)
        assertEquals("You slept well. It was 99 hours.", asked[1][1].text)
        assertTrue("99" in asked[1][2].text)
    }

    @Test
    fun answerThatFailsTwiceIsGivenUp() = runTest {
        var tries = 0
        val e = assertFailsWith<AiException> {
            checkedAnswer(listOf(ChatMessage.user("?")), emptyList()) {
                tries++
                listOf("That is 42.").asFlow()
            }
        }
        assertEquals(AiProblem.UNRELIABLE, e.problem)
        assertEquals(2, tries)
    }

    @Test
    fun handoffKeepsThePromptIntact() {
        val prompt = Prompts.handoff(context, "What stands out? 50 % + more & so on")
        val url = Handoff.CHATGPT.url(prompt)!!
        assertEquals(prompt, queryFields(url)["q"])
        assertTrue('+' !in url)
        assertNull(Handoff.CLAUDE.url("a".repeat(5000)))
        assertNull(Handoff.GEMINI.url("a"))
    }
}
