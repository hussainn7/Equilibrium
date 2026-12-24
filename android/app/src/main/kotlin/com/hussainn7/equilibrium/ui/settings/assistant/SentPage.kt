package com.hussainn7.equilibrium.ui.settings.assistant

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.ai.Prompts
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.settings.controls.Exact
import com.hussainn7.equilibrium.ui.settings.controls.FoldingRow
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.data.midSentence
import com.hussainn7.equilibrium.ui.shell.DetailScreen
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The exact text, letter by letter. Not a description of it. */
@Composable
fun SentPage() {
    val app = LocalApp.current
    val chosen = LocalDay.current.day(app.today)
    val day = if (app.summary(chosen) != null) chosen else app.summaries.keys.maxOrNull()
    var showsInstructions by rememberSaveable { mutableStateOf(false) }
    // Questions send the seven day rows too, so this is the longer of the two texts.
    val text by produceState<String?>(null, day, app.summaries, app.journal) {
        value = withContext(Dispatchers.Default) { day?.let { app.context(it)?.rendered(includeDays = true) } }
    }
    DetailScreen("What is sent") {
        if (day == null) {
            Opening(
                "Nothing yet",
                "There is no day to summarize, so there is nothing that could be sent. Come back once your data is in.",
            )
        } else {
            Opening(
                "This is all of it",
                "The text for ${midSentence(day, app.today)}, exactly as a model gets it. If you ask something, your question follows " +
                    "at the end, together with the last question and answer.",
            )
            text?.let { Exact(it, Modifier.padding(bottom = 24.dp)) }
        }
        EngravedRule()
        FoldingRow("The instructions before it", "the same for everyone", showsInstructions, { showsInstructions = !showsInstructions }) {
            Exact(Prompts.system, Modifier.padding(top = 4.dp, bottom = 24.dp))
        }
        EngravedRule()
    }
}
