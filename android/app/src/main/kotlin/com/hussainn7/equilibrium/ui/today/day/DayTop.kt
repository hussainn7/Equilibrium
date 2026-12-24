package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hussainn7.equilibrium.EquilibriumApp
import com.hussainn7.equilibrium.ui.design.HeroVial
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.hussainn7.equilibrium.ui.design.Role as Type

/**
 * The five seconds that count: the verdict, why, and the vial. Swiping sideways turns the
 * words to another day while the vial stays set into the phone.
 */
@Composable
fun DayTop(page: DayPage, isStale: Boolean, onSelect: (String) -> Unit) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val turn = rememberDayTurn(page, onSelect)
    val reason = rememberReason(page)
    Column(Modifier.turnsDays(turn)) {
        Column(
            Modifier.fillMaxWidth().then(turn.moving).padding(start = margin, end = margin, top = 14.dp)
                .semantics(mergeDescendants = true) {
                    heading()
                    customActions = listOfNotNull(
                        page.before?.let { CustomAccessibilityAction("Day before") { turn.turn(it).let { true } } },
                        page.after?.let { CustomAccessibilityAction("Day after") { turn.turn(it).let { true } } },
                    )
                },
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(page.brief.headline, Type.VERDICT)
            ReasonText(page.brief.detail, reason)
        }
        HeroVial(
            page.reading, page.key,
            Modifier.clickable(null, indication = null, enabled = page.day != null, onClickLabel = "Open Balance", role = Role.Button) {
                navigator.open(Route.Balance(page.key))
            },
            isToday = page.isToday, isStale = page.isToday && isStale, showsNumbers = !app.settings.hideScores,
        )
    }
}

/** Better wording from a model, once there is something to explain and a model to ask. */
@Composable
private fun rememberReason(page: DayPage): WrittenReason {
    val app = LocalApp.current
    val assistant = (LocalContext.current.applicationContext as EquilibriumApp).assistant
    val state by assistant.state.collectAsStateWithLifecycle()
    val mayWrite = page.isExplainable && state.isReady && state.settings.writesBrief
    val subject = page.key to app.settings.hideScores
    val written by produceState<Pair<Pair<String, Boolean>, String>?>(
        null, subject, page.day?.recovery?.score, page.reading, mayWrite, state.settings.choice,
    ) {
        if (!mayWrite) return@produceState
        // Leafing through old days should not ask a model about each of them.
        if (!page.isToday) delay(800)
        val day = page.day ?: return@produceState
        val context = withContext(Dispatchers.Default) { app.context(page.key) } ?: return@produceState
        assistant.explanation(day, context)?.let { value = subject to it }
    }
    return WrittenReason(written?.takeIf { it.first == subject }?.second, mayWrite)
}
