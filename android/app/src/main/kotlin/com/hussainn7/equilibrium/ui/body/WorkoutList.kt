package com.hussainn7.equilibrium.ui.body

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.pressable
import com.hussainn7.equilibrium.ui.shell.DayLabel
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Route

private const val FEW = 5

/** The last workouts and the load of each. A row leads to the day it was part of. */
@Composable
fun WorkoutList(sessions: List<BodyStory.Session>, summary: String) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val showsLoad = !app.settings.hideScores
    var showsAll by rememberSaveable { mutableStateOf(false) }
    Part("Workouts") {
        Text(summary, Role.REASON)
        Column {
            if (showsLoad) {
                Text(
                    "Load", Role.AXIS, Modifier.fillMaxWidth().padding(bottom = 8.dp).clearAndSetSemantics {}, color = palette.ink2,
                    align = TextAlign.End,
                )
            }
            for (session in if (showsAll) sessions else sessions.take(FEW)) {
                Rule()
                SessionRow(session, app.today, showsLoad) { navigator.open(Route.Balance(session.day)) }
            }
            if (sessions.size > FEW) {
                Rule()
                QuietButton(
                    if (showsAll) "Show fewer" else "Show all ${sessions.size} of the last three months", { showsAll = !showsAll },
                    Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun SessionRow(session: BodyStory.Session, today: String, showsLoad: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(onClick, "Open the balance of that day").defaultMinSize(minHeight = 48.dp).padding(vertical = 11.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f).alignByBaseline(), Arrangement.spacedBy(2.dp)) {
            Text(session.workout.name, Role.ROW, weight = 600)
            Text(sessionWords(session, today), Role.LABEL, color = palette.ink2)
        }
        val load = session.workout.load?.takeIf { showsLoad }?.let(Say::whole) ?: return@Row
        Text(load, Role.ROW, Modifier.alignByBaseline().semantics { contentDescription = "Load $load" }, weight = 600)
    }
}

/** "Tue 15 Dec · 42 min · 7.8 km". */
internal fun sessionWords(session: BodyStory.Session, today: String): String = listOfNotNull(
    DayLabel.short(session.day, today), Say.duration(session.workout.durationMinutes),
    session.workout.distanceMeters?.takeIf { it >= 100 }?.let { distanceText(length(it)) },
).joinToString(" · ")

@Composable
internal fun Rule() = Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
