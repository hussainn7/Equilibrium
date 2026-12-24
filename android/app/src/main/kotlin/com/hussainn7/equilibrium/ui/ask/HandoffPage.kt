package com.hussainn7.equilibrium.ui.ask

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.ai.DailyContext
import com.hussainn7.equilibrium.core.ai.Handoff
import com.hussainn7.equilibrium.core.ai.Prompts
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.PrimaryButton
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.settings.controls.Choices
import com.hussainn7.equilibrium.ui.settings.controls.Entry
import com.hussainn7.equilibrium.ui.settings.controls.EntryField
import com.hussainn7.equilibrium.ui.settings.controls.Exact
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.RowSection
import com.hussainn7.equilibrium.ui.settings.controls.oneParagraph
import com.hussainn7.equilibrium.ui.shell.DetailScreen
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.browse
import com.hussainn7.equilibrium.ui.shell.copy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Takes a question and the numbers to an assistant someone already uses. The link carries
 * health data, so the whole text is on screen before anything opens.
 */
@Composable
fun HandoffPage(day: String, question: String) {
    val app = LocalApp.current
    val phone = LocalContext.current
    val entry = rememberTextFieldState(question)
    var other by rememberSaveable { mutableStateOf(Handoff.CHATGPT) }
    var copied by remember { mutableStateOf<String?>(null) }
    val context by produceState<DailyContext?>(null, day, app.summaries, app.journal) {
        value = withContext(Dispatchers.Default) { app.context(day) }
    }
    val prompt = context?.let { Prompts.handoff(it, entry.text.trim().ifEmpty { FALLBACK }.toString()) }
    val link = prompt?.let(other::url)
    val name = other.label
    LaunchedEffect(prompt) { if (copied != prompt) copied = null }

    DetailScreen("Ask in another app") {
        Opening(
            "Use the assistant you have",
            "Any plan works, also a free one. " +
                if (link != null) {
                    "$name opens with your question and your numbers filled in."
                } else {
                    "You copy your question and your numbers here and paste them into $name."
                },
        )
        EngravedRule()
        Column(Modifier.padding(horizontal = margin, vertical = 22.dp), Arrangement.spacedBy(18.dp)) {
            Choices(Handoff.entries.map { it to it.label }, other, { other = it })
            EntryField("Your question", FALLBACK, entry, entry = Entry.SENTENCES, limit = remember { oneParagraph(LONGEST) })
        }
        EngravedRule()
        if (prompt == null) return@DetailScreen
        val how = if (link != null) {
            "It may be sent as soon as $name opens, so read it first."
        } else {
            "$name can’t be filled in from outside. The text is copied, and you paste it there."
        }
        RowSection("What $name gets", "$how From then on, ${other.company}’s terms apply.") {
            Exact(prompt, Modifier.padding(top = 12.dp, bottom = 24.dp))
        }
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = margin, vertical = 20.dp), Arrangement.spacedBy(4.dp),
            Alignment.CenterHorizontally,
        ) {
            PrimaryButton(
                if (link != null) "Open $name" else "Copy and open $name",
                {
                    if (link == null) phone.copy(prompt, isPrivate = true)
                    phone.browse(link ?: other.home)
                },
            )
            QuietButton(
                if (copied == prompt) "Copied" else "Only copy the text",
                {
                    phone.copy(prompt, isPrivate = true)
                    copied = prompt
                },
            )
        }
    }
}

private const val FALLBACK = "What stands out in my numbers?"

/** Longer than a question in the app may be, because nothing here cuts it off. */
private const val LONGEST = 1000
