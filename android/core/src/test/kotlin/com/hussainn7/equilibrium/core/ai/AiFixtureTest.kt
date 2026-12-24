package com.hussainn7.equilibrium.core.ai

import com.hussainn7.equilibrium.core.Fixtures
import com.hussainn7.equilibrium.core.engine.Analyzer
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.JournalEngine
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.JournalEntry
import com.hussainn7.equilibrium.core.model.JournalFactor
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Test
import java.time.ZoneOffset
import kotlin.test.assertEquals

/** A model has to see the same words on iOS and Android, and the rules have to say the same without one. */
class AiFixtureTest {
    @Serializable
    private data class Expected(
        val journal: Map<String, List<JournalFactor>>,
        val prompts: Map<String, String>,
        val contexts: Map<String, String>,
        val answers: Map<String, Map<String, String>>,
        /** The same for people who chose words instead of scores. */
        val contextsInWords: Map<String, String>,
        val answersInWords: Map<String, Map<String, String>>,
    )

    private val want = Json.decodeFromString<Expected>(Fixtures.assistantText)
    private val journal = want.journal.mapValues { (day, factors) -> JournalEntry(day, factors.toSet()) }
    private val all = Analyzer.run(Fixtures.days, zone = ZoneOffset.UTC)
    private val effects = JournalEngine.effects(
        journal, all.mapNotNull { (key, day) -> day.recovery?.let { key to it.score } }.toMap(),
    )

    private fun history(day: DaySummary) = DayKey.last(35, DayKey.addDays(day.date, -1)).mapNotNull(all::get)

    private fun context(day: DaySummary, hidesScores: Boolean = false) =
        DailyContextBuilder.build(day, history(day), journal[day.date]?.factors.orEmpty(), effects, hidesScores)

    @Test
    fun contextsMatchTheSharedFixtures() {
        assertEquals(want.contexts.keys, all.keys)
        for ((key, text) in want.contexts) assertEquals(text, context(all.getValue(key)).rendered(includeDays = true))
        for ((key, text) in want.contextsInWords) {
            assertEquals(text, context(all.getValue(key), hidesScores = true).rendered(includeDays = true))
        }
    }

    @Test
    fun ruleAnswersMatchTheSharedFixtures() {
        fun answers(day: DaySummary, hidesScores: Boolean) = RuleAnswers.Question.entries.associate {
            it.text to RuleAnswers.answer(it, day, history(day), hidesScores = hidesScores)
        }
        for ((key, answers) in want.answers) assertEquals(answers, answers(all.getValue(key), hidesScores = false))
        for ((key, answers) in want.answersInWords) assertEquals(answers, answers(all.getValue(key), hidesScores = true))
    }

    @Test
    fun promptsMatchTheSharedFixtures() {
        val last = context(all.values.last())
        val got = mapOf(
            "system" to Prompts.system,
            "brief" to Prompts.brief(last),
            "question" to Prompts.question("Is 50 % enough? " + "Tell me more. ".repeat(40), last),
            "correctNumbers" to Prompts.correction(OutputCheck.UnknownNumbers(listOf("12", "4.5"))),
            "correctWords" to Prompts.correction(OutputCheck.MedicalWording(listOf("disease"))),
            "handoff" to Prompts.handoff(last, "What stands out?"),
        )
        assertEquals(want.prompts, got)
    }

    @Serializable
    private class AnswerCheck(val text: String, val sources: List<String>, val result: String, val found: List<String> = emptyList())

    @Test
    fun answerChecksMatchTheSharedCases() {
        for (case in Json.decodeFromString<List<AnswerCheck>>(Fixtures.answerChecksText)) {
            val expected = when (case.result) {
                "ok" -> OutputCheck.Ok
                "empty" -> OutputCheck.Empty
                "unknownNumbers" -> OutputCheck.UnknownNumbers(case.found)
                else -> OutputCheck.MedicalWording(case.found)
            }
            assertEquals(expected, OutputValidator.check(case.text, case.sources), case.text)
        }
    }
}
