package com.hussainn7.equilibrium.ui.settings.assistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ai.Assistant
import com.hussainn7.equilibrium.ai.AssistantState
import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.PrimaryButton
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.settings.SettingsPage
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
import com.hussainn7.equilibrium.ui.settings.controls.Statements
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Route

/** Asked once per company, before anything can be sent. */
@Composable
internal fun ConsentSection(assistant: Assistant, state: AssistantState, choice: AiChoice) {
    val navigator = LocalNavigator.current
    val isLocal = choice == AiChoice.LOCAL
    val recipient = if (isLocal) state.hostOutsideHome ?: "this address" else choice.firstCompany
    Opening("Send your numbers to $recipient?", choice.whyItAsks, isNews = isLocal)
    EngravedRule()
    Part("What is sent") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Statements(
                "Recovery, sleep, load, heart rate variability and resting heart rate of seven days, one line each",
                "What stands out on the day you look at",
                "What you tapped in Notes, such as “late meal”",
                "Your question and the answer before it",
            )
            QuietButton("Show what is sent", { navigator.open(Route.Setting(SettingsPage.Sent)) })
        }
    }
    Part("What is never sent") {
        Statements("Your name, age or location", "Heart rate by the minute", "The line you write yourself in Notes")
    }
    Part("When, and to whom") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(choice.whatHappensThere, Role.REASON)
            SmallPrint(
                "It is sent when you ask a question, and when there is something new to explain on Today. You can turn the second one " +
                    "off, and disconnect at any time.",
            )
        }
    }
    Column(
        Modifier.fillMaxWidth().padding(start = margin, end = margin, top = 20.dp, bottom = 24.dp), Arrangement.spacedBy(4.dp),
        Alignment.CenterHorizontally,
    ) {
        PrimaryButton("Allow sending to ${if (isLocal) "it" else choice.firstCompany}", { assistant.allow(choice) })
        QuietButton("Not now", { navigator.back() })
    }
    // An address is connected before the question comes up, so there is a way to drop it.
    if (choice in state.connected) {
        EngravedRule()
        DisconnectRow(assistant, choice)
    }
}
