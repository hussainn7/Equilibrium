package com.hussainn7.equilibrium.ui.settings.assistant

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ai.AssistantState
import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.LineRow
import com.hussainn7.equilibrium.ui.design.isLargeText
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.settings.PageRow
import com.hussainn7.equilibrium.ui.settings.SettingsPage
import com.hussainn7.equilibrium.ui.settings.controls.Hairline
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.RowSection
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
import com.hussainn7.equilibrium.ui.settings.controls.SwitchRow
import com.hussainn7.equilibrium.ui.settings.controls.Tag
import com.hussainn7.equilibrium.ui.shell.DetailScreen
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Route

/** In the list of Settings: who writes now. */
@Composable
fun AssistantSummary() {
    val assistant = currentAssistant()
    val state by assistant.current()
    KeepOnDeviceCurrent(assistant, state.settings.choice)
    RowSection("Who writes the words", note = "Scores never depend on this.") {
        PageRow(state.writer.writer, SettingsPage.Choices, state.writerDetail)
    }
}

/** Every way to get words, from free to paid. */
@Composable
fun ChoicesPage() {
    val assistant = currentAssistant()
    val state by assistant.current()
    KeepOnDeviceCurrent(assistant, state.settings.choice)
    DetailScreen("Who writes the words") {
        Opening(
            if (state.writer == AiChoice.OFF) "Simple rules do the writing" else "${state.writer.writer} does the writing",
            "Scores, ranges and advice always come from plain code. A language model can only do two things: word the explanation on " +
                "Today, and answer questions of your own.",
        )
        EngravedRule()
        RowSection("Free and private") { ChoiceRow(state, AiChoice.ON_DEVICE) }
        RowSection("With an account you have", note = "Your numbers go to that company. The app asks you first.") {
            ChoiceRow(state, AiChoice.CHATGPT)
            for (choice in listOf(AiChoice.OPENROUTER, AiChoice.ANTHROPIC, AiChoice.OPENAI, AiChoice.GEMINI)) {
                Hairline()
                ChoiceRow(state, choice)
            }
        }
        RowSection("Without an account") {
            ChoiceRow(state, AiChoice.LOCAL)
            Hairline()
            ChoiceRow(state, AiChoice.OFF)
        }
        if (state.isReady) {
            RowSection {
                SwitchRow(
                    "Word the explanation on Today", "Off means only your own questions go to the model.", state.settings.writesBrief,
                    { isOn -> assistant.updateSettings { it.copy(writesBrief = isOn) } },
                )
            }
        }
        SmallPrint(
            "Every answer is checked before you see it. If it holds a number that isn’t in your data, or names an illness, it is " +
                "thrown away. Answers are still made by AI, can be wrong, and are not medical advice.",
            Modifier.padding(horizontal = margin, vertical = 22.dp),
        )
    }
}

@Composable
private fun ChoiceRow(state: AssistantState, choice: AiChoice) {
    val navigator = LocalNavigator.current
    val isWriting = state.writer == choice
    val isPreview = choice == AiChoice.CHATGPT
    // The tag has no room next to very large words.
    val detail = state.detail(choice) + if (isPreview && isLargeText) ", preview" else ""
    LineRow(
        choice.label, { navigator.open(Route.Setting(SettingsPage.Choice(choice))) }, Modifier.semantics { selected = isWriting }, detail,
    ) {
        if (isPreview && !isLargeText) Tag("Preview")
        if (isWriting) Icon(IconKind.CHECK, Modifier.padding(end = 2.dp), scale = 0.85f)
    }
}
