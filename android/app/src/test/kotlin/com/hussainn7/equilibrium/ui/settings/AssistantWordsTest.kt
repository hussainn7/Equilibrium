package com.hussainn7.equilibrium.ui.settings

import com.hussainn7.equilibrium.ai.AssistantState
import com.hussainn7.equilibrium.ai.ConnectFailure
import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.core.ai.AiModel
import com.hussainn7.equilibrium.core.ai.AiProblem
import com.hussainn7.equilibrium.core.ai.AiSettings
import com.hussainn7.equilibrium.core.ai.OnDeviceStatus
import com.hussainn7.equilibrium.ui.settings.assistant.advice
import com.hussainn7.equilibrium.ui.settings.assistant.detail
import com.hussainn7.equilibrium.ui.settings.assistant.hostOutsideHome
import com.hussainn7.equilibrium.ui.settings.assistant.matching
import com.hussainn7.equilibrium.ui.settings.assistant.modelName
import com.hussainn7.equilibrium.ui.settings.assistant.pitch
import com.hussainn7.equilibrium.ui.settings.assistant.words
import com.hussainn7.equilibrium.ui.settings.assistant.writerDetail
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class AssistantWordsTest {
    private fun local(address: String, vararg consented: AiChoice) =
        AssistantState(AiSettings(AiChoice.LOCAL, localAddress = address, consented = consented.toSet()), connected = setOf(AiChoice.LOCAL))

    @Test
    fun `only an address at home is said to be in the own network`() {
        val home = local("192.168.1.20:11434")
        assertNull(home.hostOutsideHome)
        assertEquals("in your own network", home.writerDetail)
        assertEquals("connected", home.detail(AiChoice.LOCAL))

        val away = local("https://models.example.com:8443/v1")
        assertEquals("models.example.com", away.hostOutsideHome)
        assertEquals("not allowed yet", away.detail(AiChoice.LOCAL))
        // Until it is allowed the rules write.
        assertEquals("no AI", away.writerDetail)
        assertEquals("at models.example.com", local("https://models.example.com:8443/v1", AiChoice.LOCAL).writerDetail)
    }

    @Test
    fun `the model on the phone never promises that nothing leaves it`() {
        assertContains(AiChoice.ON_DEVICE.pitch, "sends Google technical diagnostics")
        for (words in OnDeviceStatus.entries.map { it.advice("It answers.") } + AiChoice.entries.map { it.pitch }) {
            assertFalse(words.contains("nothing leaves", ignoreCase = true), words)
        }
    }

    @Test
    fun `a failed connection says whose fault it is and what to do`() {
        fun words(choice: AiChoice, problem: AiProblem) = ConnectFailure(choice, problem, problem.message).words
        assertContains(words(AiChoice.ANTHROPIC, AiProblem.BAD_KEY), "Copy it once more")
        assertContains(words(AiChoice.OPENROUTER, AiProblem.BAD_KEY), "didn’t accept the sign-in")
        assertContains(words(AiChoice.LOCAL, AiProblem.UNREACHABLE), "Is the computer on")
        assertEquals(AiProblem.NO_BROWSER.message, words(AiChoice.CHATGPT, AiProblem.NO_BROWSER))
    }

    @Test
    fun `a model is named even before the list is there`() {
        val state = AssistantState(AiSettings(AiChoice.OPENROUTER, models = mapOf(AiChoice.OPENROUTER to "maker/small")))
        assertEquals("maker/small", state.modelName)
        assertEquals("Small", state.copy(models = listOf(AiModel("maker/small", "Small"))).modelName)
        assertEquals("chosen for you", AssistantState(AiSettings(AiChoice.OPENROUTER)).modelName)
    }

    @Test
    fun `searching looks at names and makers`() {
        val models = listOf(AiModel("maker/small", "Small One"), AiModel("other/large", "Large"))
        assertEquals(models, matching(models, " "))
        assertEquals(listOf("maker/small"), matching(models, "MAKER").map { it.id })
        assertEquals(listOf("other/large"), matching(models, "large ").map { it.id })
        assertEquals(listOf("other/large"), matching(models, "large other").map { it.id })
    }
}
