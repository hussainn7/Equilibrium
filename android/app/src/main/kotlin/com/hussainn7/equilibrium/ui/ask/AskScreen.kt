package com.hussainn7.equilibrium.ui.ask

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.ai.Exchange
import com.hussainn7.equilibrium.core.ai.RuleAnswers
import com.hussainn7.equilibrium.data.AppClock
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.LineRow
import com.hussainn7.equilibrium.ui.design.enamel
import com.hussainn7.equilibrium.ui.design.keepingLastWords
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.settings.PageRow
import com.hussainn7.equilibrium.ui.settings.SettingsPage
import com.hussainn7.equilibrium.ui.settings.assistant.KeepOnDeviceCurrent
import com.hussainn7.equilibrium.ui.settings.assistant.current
import com.hussainn7.equilibrium.ui.settings.assistant.currentAssistant
import com.hussainn7.equilibrium.ui.settings.controls.Hairline
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.RowSection
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
import com.hussainn7.equilibrium.ui.shell.DayLabel
import com.hussainn7.equilibrium.ui.shell.HeaderRule
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Route
import com.hussainn7.equilibrium.ui.shell.Sheet
import com.hussainn7.equilibrium.ui.shell.SheetHeader
import com.hussainn7.equilibrium.ui.shell.page
import java.time.ZoneId

/**
 * The fixed questions are answered by plain rules and always work. Questions of one's own
 * need a model, so the field for them is only there when one can answer.
 */
@Composable
fun AskScreen(day: String, topic: Sheet.Topic, close: () -> Unit) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val assistant = currentAssistant()
    val state by assistant.current()
    KeepOnDeviceCurrent(assistant, state.settings.choice)
    val summary = app.summary(day)
    val exchanges = remember(state.exchanges, day) { state.exchanges.about(day) }
    val questions = openQuestions(topic, day == app.today, exchanges)
    val draft = rememberTextFieldState()
    val list = rememberLazyListState()
    ScrollsToNewest(exchanges) { list.animateScrollToItem(it) }

    fun ask(question: String) {
        app.context(day)?.let { assistant.ask(question, it) }
    }

    fun ask(question: RuleAnswers.Question) {
        val hour = AppClock.now().atZone(ZoneId.systemDefault()).hour
        summary?.let { assistant.ask(question, it, app.history(day), hour, app.settings.hideScores) }
    }

    Column(Modifier.fillMaxSize().enamel().imePadding()) {
        SheetHeader("Ask", close, note = DayLabel.short(day, app.today))
        val isScrolled by remember { derivedStateOf { list.canScrollBackward } }
        HeaderRule(isScrolled)
        if (summary == null) {
            Opening("Nothing to ask yet", "There is no data for this day. Once a night has arrived, you can ask about it here.")
            return@Column
        }
        LazyColumn(Modifier.weight(1f), list, horizontalAlignment = Alignment.CenterHorizontally) {
            items(exchanges, key = { it.id }) { exchange ->
                ExchangeView(exchange, onRetry = { ask(exchange.question) }, Modifier.page())
            }
            item(key = "questions") {
                Column(Modifier.page()) {
                    if (exchanges.isEmpty()) {
                        Opening(
                            openingTitle(topic, day == app.today),
                            "These answers come straight from your numbers, by plain rules and without AI.",
                        )
                        EngravedRule()
                    }
                    if (questions.isNotEmpty()) {
                        RowSection(if (exchanges.isEmpty()) null else "Also answered by rules") {
                            questions.forEachIndexed { i, question ->
                                if (i > 0) Hairline()
                                LineRow(question.text.keepingLastWords, { ask(question) }, showsArrow = false)
                            }
                        }
                    }
                }
            }
            item(key = "own") {
                Column(Modifier.page()) {
                    RowSection("Your own question", state.ownQuestion) {
                        if (!state.isReady) {
                            PageRow("Choose who answers", SettingsPage.Choices)
                            Hairline()
                        }
                        LineRow(
                            "Ask in another app",
                            {
                                val question = draft.text.trim().toString().ifEmpty { exchanges.lastOrNull()?.question.orEmpty() }
                                navigator.open(Route.Setting(SettingsPage.Handoff(day, question)))
                            },
                            detail = "ChatGPT, Claude or Gemini",
                        )
                    }
                    SmallPrint(
                        (if (state.isReady) "An answer can still be wrong, and none is medical advice. " else "Not medical advice. ") +
                            "If something worries you, talk to a doctor.",
                        Modifier.padding(start = margin, end = margin, top = 22.dp, bottom = 32.dp).then(
                            if (state.isReady) Modifier else Modifier.navigationBarsPadding(),
                        ),
                    )
                }
            }
        }
        if (state.isReady) {
            AskField(
                draft, isWriting = exchanges.lastOrNull()?.state == Exchange.State.Writing,
                onSend = {
                    ask(draft.text.toString().trim())
                    draft.clearText()
                },
                onStop = { assistant.stop() },
            )
        }
    }
}

/** Brings a new question to the top. Coming back to the sheet moves nothing. */
@Composable
private fun ScrollsToNewest(exchanges: List<Exchange>, scroll: suspend (Int) -> Unit) {
    val newest = exchanges.lastOrNull()?.id
    var seen by rememberSaveable { mutableStateOf(newest) }
    LaunchedEffect(newest) {
        if (newest != null && newest != seen) scroll(exchanges.lastIndex)
        seen = newest
    }
}
