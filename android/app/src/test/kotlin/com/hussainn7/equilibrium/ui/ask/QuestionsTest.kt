package com.hussainn7.equilibrium.ui.ask

import com.hussainn7.equilibrium.ai.AssistantState
import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.core.ai.AiProblem
import com.hussainn7.equilibrium.core.ai.AiSettings
import com.hussainn7.equilibrium.core.ai.Exchange
import com.hussainn7.equilibrium.core.ai.OnDeviceStatus
import com.hussainn7.equilibrium.core.ai.RuleAnswers.Question
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.daysAgo
import com.hussainn7.equilibrium.ui.settings.SettingsPage
import com.hussainn7.equilibrium.ui.shell.Sheet
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class QuestionsTest {
    private val failed = Exchange.State.Failed(AiProblem.SERVER, "The provider had a problem.")

    @Test
    fun `the topic comes first and what was asked is gone`() {
        for (topic in Sheet.Topic.entries) {
            assertEquals(Question.entries.toSet(), openQuestions(topic, isToday = true, emptyList()).toSet())
        }
        assertEquals(Question.SLEEP, openQuestions(Sheet.Topic.SLEEP, isToday = true, emptyList()).first())
        assertEquals(Question.WEEK, openQuestions(Sheet.Topic.TRENDS, isToday = true, emptyList()).first())
        val asked = listOf(Exchange(TODAY, Question.SLEEP.text))
        assertFalse(Question.SLEEP in openQuestions(Sheet.Topic.SLEEP, isToday = true, asked))
    }

    @Test
    fun `how hard to go is only asked while the day lasts`() {
        for (topic in Sheet.Topic.entries) assertFalse(Question.TODAY in openQuestions(topic, isToday = false, emptyList()))
    }

    @Test
    fun `a failed try goes once the same question was asked again`() {
        val first = Exchange(TODAY, "Why?", state = failed)
        val other = Exchange(TODAY, "How?", state = failed)
        val yesterday = Exchange(daysAgo(1), "Why?", state = Exchange.State.Done)
        val again = Exchange(TODAY, "Why?")
        assertEquals(listOf(first, other), listOf(first, yesterday, other).about(TODAY))
        assertEquals(listOf(other, again), listOf(first, yesterday, other, again).about(TODAY))
        // An answer stays, even when the question comes up again.
        val answered = first.copy(state = Exchange.State.Done)
        assertEquals(listOf(answered, again), listOf(answered, again).about(TODAY))
    }

    @Test
    fun `the words say what is missing for a question of one's own`() {
        fun words(choice: AiChoice, state: AssistantState = AssistantState()) =
            state.copy(settings = state.settings.copy(choice = choice)).ownQuestion
        assertContains(words(AiChoice.OFF), "you chose to use none")
        assertContains(words(AiChoice.ANTHROPIC), "None is connected yet")
        assertContains(words(AiChoice.ON_DEVICE, AssistantState(onDevice = OnDeviceStatus.NOT_SUPPORTED)), "doesn’t run on this one")
        // While looking there is nothing to explain yet, and no gap where the reason would be.
        assertFalse("  " in words(AiChoice.ON_DEVICE, AssistantState(onDevice = OnDeviceStatus.CHECKING)))
        val away = AssistantState(AiSettings(localAddress = "https://models.example.com"), connected = setOf(AiChoice.LOCAL))
        assertContains(words(AiChoice.LOCAL, away), "haven’t allowed")
        assertContains(words(AiChoice.OPENAI, AssistantState(AiSettings(consented = setOf(AiChoice.OPENAI)), connected = setOf(AiChoice.OPENAI))), "Write it below")
    }

    @Test
    fun `a failure leads to where it can be put right`() {
        assertEquals(SettingsPage.Models, fix(AiProblem.MODEL_NOT_FOUND, AiChoice.OPENROUTER)?.page)
        assertEquals(SettingsPage.Choice(AiChoice.GEMINI), fix(AiProblem.BAD_KEY, AiChoice.GEMINI)?.page)
        // There is only one model on the phone.
        assertEquals(SettingsPage.Choice(AiChoice.ON_DEVICE), fix(AiProblem.UNRELIABLE, AiChoice.ON_DEVICE)?.page)
        assertNull(fix(AiProblem.STOPPED, AiChoice.OPENAI))
        assertNull(fix(AiProblem.SERVER, null))
    }
}
