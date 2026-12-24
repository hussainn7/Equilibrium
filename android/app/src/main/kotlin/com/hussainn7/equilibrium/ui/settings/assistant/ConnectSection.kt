package com.hussainn7.equilibrium.ui.settings.assistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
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
import com.hussainn7.equilibrium.ui.design.isLargeText
import com.hussainn7.equilibrium.ui.settings.PageRow
import com.hussainn7.equilibrium.ui.settings.SettingsPage
import com.hussainn7.equilibrium.ui.settings.controls.Directions
import com.hussainn7.equilibrium.ui.settings.controls.Entry
import com.hussainn7.equilibrium.ui.settings.controls.EntryField
import com.hussainn7.equilibrium.ui.settings.controls.Notice
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
import com.hussainn7.equilibrium.ui.settings.controls.WorkingButton
import com.hussainn7.equilibrium.ui.settings.controls.aboveKeyboard
import com.hussainn7.equilibrium.ui.shell.browse
import java.net.URI

/**
 * Sign-in, key or address, whichever this choice needs. Checked at once, so a mistake shows
 * here and not later as a missing answer.
 */
@Composable
internal fun ConnectSection(assistant: Assistant, state: AssistantState, choice: AiChoice) {
    val title = when (choice) {
        AiChoice.CHATGPT -> "The ChatGPT plan you have"
        AiChoice.OPENROUTER -> "One sign-in, many models"
        AiChoice.LOCAL -> "A model of your own"
        else -> "Your own ${choice.label} key"
    }
    Opening(title, choice.pitch) { choice.caution?.let { SmallPrint(it, Modifier.padding(top = 2.dp)) } }
    EngravedRule()
    Part {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when {
                choice.takesKey -> Key(assistant, state, choice)
                choice == AiChoice.LOCAL -> Address(assistant, state)
                else -> SignIn(assistant, state, choice)
            }
        }
    }
    if (choice.sendsDataToCompany) {
        PageRow("Show what is sent", SettingsPage.Sent)
        EngravedRule()
    }
}

@Composable
private fun SignIn(assistant: Assistant, state: AssistantState, choice: AiChoice) {
    Failure(state, choice)
    WorkingButton(
        if (choice == AiChoice.CHATGPT) "Continue with ChatGPT" else "Sign in with OpenRouter", "Waiting for ${choice.firstCompany}",
        isWorking = state.connecting != null, onClick = { assistant.signIn(choice) },
    )
}

@Composable
private fun Key(assistant: Assistant, state: AssistantState, choice: AiChoice) {
    val context = LocalContext.current
    // Turning the phone keeps the key. It never goes into the saved state, which Android writes to disk.
    val entry = retain { TextFieldState() }
    var tried by retain { mutableStateOf<String?>(null) }
    val submit = submitting(entry, state) {
        tried = it
        assistant.connect(choice, it)
    }
    choice.keyPage?.let { page ->
        Column {
            Text("Make a key on ${choice.company}’s page, copy it, and paste it here.", Role.REASON)
            QuietButton("Open ${URI(page).host}", { context.browse(page) })
        }
    }
    Together {
        EntryField("API key", "Your key", entry, entry = Entry.SECRET, onPaste = submit, onSubmit = submit)
        if (entry.isAbout(tried)) Failure(state, choice)
        WorkingButton(
            "Connect", "Checking the key", isWorking = state.connecting != null, onClick = submit, enabled = entry.text.isNotBlank(),
        )
    }
    SmallPrint("The key is stored encrypted on this phone and only ever sent to ${choice.company}.")
}

@Composable
private fun Address(assistant: Assistant, state: AssistantState) {
    val entry = rememberTextFieldState()
    var tried by rememberSaveable { mutableStateOf<String?>(null) }
    val submit = submitting(entry, state) {
        tried = it
        assistant.connectLocal(it)
    }
    Directions(
        "Both programs only listen to their own computer at first. In LM Studio, turn on **Serve on Local Network**. Start Ollama " +
            "with **OLLAMA_HOST=0.0.0.0**.",
    )
    Together {
        EntryField("Address of the computer", "192.168.1.20:11434", entry, entry = Entry.ADDRESS, onPaste = {}, onSubmit = submit)
        if (entry.isAbout(tried)) Failure(state, AiChoice.LOCAL)
        WorkingButton(
            "Connect", "Looking for the computer", isWorking = state.connecting != null, onClick = submit,
            enabled = entry.text.isNotBlank(),
        )
    }
    SmallPrint(
        "An address at home works while you are there. One from outside has to start with https. Small models that answer without " +
            "thinking first do best.",
    )
}

/** The field and its button, both in sight while typing. Very large letters leave room for the field alone. */
@Composable
private fun Together(content: @Composable ColumnScope.() -> Unit) =
    Column(if (isLargeText) Modifier else Modifier.aboveKeyboard(), Arrangement.spacedBy(16.dp), content = content)

/** What went wrong stops being true once the text is a different one. */
private fun TextFieldState.isAbout(tried: String?): Boolean = tried == null || text.trim().contentEquals(tried)

/** Puts the keyboard away, so that an answer never hides behind it. */
@Composable
private fun submitting(entry: TextFieldState, state: AssistantState, connect: (String) -> Unit): () -> Unit {
    val focus = LocalFocusManager.current
    return {
        val text = entry.text.toString().trim()
        if (text.isNotEmpty() && state.connecting == null) {
            focus.clearFocus()
            connect(text)
        }
    }
}

@Composable
private fun Failure(state: AssistantState, choice: AiChoice) {
    state.failure?.takeIf { it.choice == choice }?.let { Notice(it.words) }
}
