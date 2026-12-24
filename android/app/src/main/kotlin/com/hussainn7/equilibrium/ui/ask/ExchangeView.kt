package com.hussainn7.equilibrium.ui.ask

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.ai.AiProblem
import com.hussainn7.equilibrium.core.ai.Exchange
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.settings.assistant.writer
import com.hussainn7.equilibrium.ui.settings.controls.Notice
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
import com.hussainn7.equilibrium.ui.settings.controls.WorkingMark
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Route
import com.hussainn7.equilibrium.ui.shell.copy
import kotlinx.coroutines.delay

/** A number stays on one line with its unit, as in 7 h 43 min. */
internal val String.keepingUnits: String get() = replace(beforeUnit, "\u00A0")

private val beforeUnit = Regex("""(?<=\d) (?=(h|min|bpm|ms|rpm)\b)|(?<=\d h) (?=\d+ min\b)""")

/** One question and its answer, set like a paragraph with a heading. No bubbles. */
@Composable
internal fun ExchangeView(exchange: Exchange, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val state = exchange.state
    Column(modifier) {
        Column(
            Modifier.fillMaxWidth().padding(start = margin, end = margin, top = 22.dp, bottom = 12.dp).animateContentSize(tween(250)),
            Arrangement.spacedBy(10.dp),
        ) {
            Text(exchange.question, Role.SECTION, Modifier.semantics { heading() })
            if (exchange.answer.isNotEmpty()) {
                SelectionContainer {
                    // TalkBack reads the answer once it is complete, not every sentence as it comes in.
                    Text(
                        exchange.answer.keepingUnits, Role.REASON,
                        Modifier.semantics { if (state == Exchange.State.Done) liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            when (state) {
                Exchange.State.Writing -> Writing(exchange)
                Exchange.State.Done -> Signature(exchange)
                is Exchange.State.Failed -> Failure(state, exchange, onRetry)
            }
        }
        EngravedRule()
    }
}

@Composable
private fun Writing(exchange: Exchange) {
    Row(
        Modifier.defaultMinSize(minHeight = 48.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        WorkingMark()
        SmallPrint(if (exchange.answer.isEmpty()) "${exchange.source?.writer ?: "The model"} is reading your numbers" else "Writing")
    }
}

@Composable
private fun Signature(exchange: Exchange) {
    val context = LocalContext.current
    var wasCopied by remember { mutableStateOf(false) }
    LaunchedEffect(wasCopied) {
        delay(2000)
        wasCopied = false
    }
    FlowRow(
        Modifier.fillMaxWidth(), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        SmallPrint(exchange.signature, Modifier.padding(end = 12.dp))
        QuietButton(
            if (wasCopied) "Copied" else "Copy",
            {
                context.copy(exchange.answer, isPrivate = true)
                wasCopied = true
            },
        )
    }
}

@Composable
private fun Failure(state: Exchange.State.Failed, exchange: Exchange, onRetry: () -> Unit) {
    val navigator = LocalNavigator.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (state.problem == AiProblem.STOPPED) SmallPrint("You stopped this answer.") else Notice(state.message)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            QuietButton("Try again", onRetry)
            fix(state.problem, exchange.source)?.let { QuietButton(it.label, { navigator.open(Route.Setting(it.page)) }) }
        }
    }
}
