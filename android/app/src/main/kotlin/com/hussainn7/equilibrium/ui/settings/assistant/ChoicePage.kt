package com.hussainn7.equilibrium.ui.settings.assistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ai.Assistant
import com.hussainn7.equilibrium.ai.AssistantState
import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.PrimaryButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.tick
import com.hussainn7.equilibrium.ui.settings.PageRow
import com.hussainn7.equilibrium.ui.settings.SettingsPage
import com.hussainn7.equilibrium.ui.settings.controls.ConfirmButton
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.shell.DetailScreen

/**
 * One way to get words, step by step: what it is, permission to send numbers, connecting,
 * and once connected, using or leaving it.
 */
@Composable
fun ChoicePage(choice: AiChoice) {
    val assistant = currentAssistant()
    val state by assistant.current()
    val isConnected = choice in state.connected
    val asks = state.needsConsent(choice)
    // A new step starts at its top, not where the last one was scrolled to.
    key(isConnected, asks) {
        DetailScreen(choice.label) {
            when {
                choice == AiChoice.ON_DEVICE -> OnDeviceSection(assistant, state)
                choice == AiChoice.OFF -> {
                    Opening("Simple rules", choice.pitch)
                    EngravedRule()
                    UseSection(assistant, state, choice)
                }
                asks -> ConsentSection(assistant, state, choice)
                isConnected -> ConnectedSection(assistant, state, choice)
                else -> ConnectSection(assistant, state, choice)
            }
        }
    }
}

/** Makes this one the writer, or says that it is. */
@Composable
internal fun UseSection(assistant: Assistant, state: AssistantState, choice: AiChoice) {
    val view = LocalView.current
    val place = Modifier.fillMaxWidth().padding(horizontal = margin, vertical = 20.dp)
    if (state.settings.choice == choice) {
        Row(
            place.defaultMinSize(minHeight = 54.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(10.dp),
            Alignment.CenterVertically,
        ) {
            Icon(IconKind.CHECK)
            Text(if (choice == AiChoice.OFF) "In use. No AI anywhere in the app." else "In use", Role.ROW, weight = 600)
        }
    } else {
        val name = when (choice) {
            AiChoice.OFF -> "simple rules"
            AiChoice.ON_DEVICE -> "this"
            AiChoice.LOCAL -> "your computer"
            else -> choice.writer
        }
        PrimaryButton(
            "Use $name",
            {
                view.tick()
                assistant.updateSettings { it.copy(choice = choice) }
            },
            place,
        )
    }
}

/** Connected and allowed: use it, pick a model, see what is sent, leave. */
@Composable
private fun ConnectedSection(assistant: Assistant, state: AssistantState, choice: AiChoice) {
    val isChosen = state.settings.choice == choice
    LaunchedEffect(isChosen) { if (isChosen && state.models.isEmpty()) assistant.loadModels() }
    Opening("${choice.owned} is connected", if (isChosen) state.duties else choice.pitch)
    EngravedRule()
    UseSection(assistant, state, choice)
    EngravedRule()
    if (isChosen) {
        PageRow("Model", SettingsPage.Models, state.modelName)
        EngravedRule()
    }
    PageRow("Show what is sent", SettingsPage.Sent)
    EngravedRule()
    DisconnectRow(assistant, choice)
}

@Composable
internal fun DisconnectRow(assistant: Assistant, choice: AiChoice) = Column {
    ConfirmButton(
        "Disconnect", choice.goodbye, { assistant.disconnect(choice) }, Modifier.padding(horizontal = margin, vertical = 8.dp),
    )
    EngravedRule()
}
