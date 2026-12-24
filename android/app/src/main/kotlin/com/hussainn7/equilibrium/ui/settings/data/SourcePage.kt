package com.hussainn7.equilibrium.ui.settings.data

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.data.SyncLogEntry
import com.hussainn7.equilibrium.data.AppProblem
import com.hussainn7.equilibrium.data.DataSource
import com.hussainn7.equilibrium.data.health.HealthConnectAccess
import com.hussainn7.equilibrium.data.health.HealthStatus
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.LineRow
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.PrimaryButton
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.settings.SettingsPage
import com.hussainn7.equilibrium.ui.settings.controls.ConfirmButton
import com.hussainn7.equilibrium.ui.settings.controls.FoldingRow
import com.hussainn7.equilibrium.ui.settings.controls.Hairline
import com.hussainn7.equilibrium.ui.settings.controls.Notice
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.OutMark
import com.hussainn7.equilibrium.ui.settings.controls.RowSection
import com.hussainn7.equilibrium.ui.shell.AppState
import com.hussainn7.equilibrium.ui.shell.DetailScreen
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.LocalRepository
import com.hussainn7.equilibrium.ui.shell.Route
import com.hussainn7.equilibrium.ui.shell.open

/** What is connected, whether it works, and every way to change that. */
@Composable
fun SourcePage() {
    val app = LocalApp.current
    // Another source starts at the top, where its name is.
    key(app.settings.source) {
        DetailScreen("Your data") {
            when (app.settings.source) {
                DataSource.HEALTH_CONNECT -> Connected(app)
                else -> NotConnected(app)
            }
        }
    }
}

@Composable
private fun NotConnected(app: AppState) {
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    val isDemo = app.settings.isDemo
    Opening(
        app.settings.source.label,
        when {
            isDemo -> "Months of a made-up person. Nothing here is about you."
            app.hasData -> "Nothing new comes in. The days already on this phone are still here."
            else -> "Connect Health Connect, and the app fills in from there."
        },
    ) {
        PrimaryButton(
            "Connect Health Connect", { navigator.open(Route.Setting(SettingsPage.Connect)) }, Modifier.padding(top = 14.dp),
        )
    }
    EngravedRule()
    if (isDemo) {
        LineRow("End the demo", { repository.disconnect() }, showsArrow = false)
    } else {
        LineRow("Demo data", { repository.startDemo() }, detail = "to look around", showsArrow = false)
    }
    EngravedRule()
}

@Composable
private fun Connected(app: AppState) {
    val repository = LocalRepository.current
    val context = LocalContext.current
    val access by rememberAccess()
    val found by rememberFoundData()
    Opening("Health Connect", state(app, access)) {
        val problem = app.problem
        when {
            app.sync.isSyncing -> SyncScale(app.sync.progress, Modifier.padding(top = 16.dp))
            problem != null -> Column(Modifier.padding(top = 8.dp), Arrangement.spacedBy(4.dp)) {
                Notice(problem.message)
                ProblemFix(problem)
            }
        }
        if (!app.sync.isSyncing) QuietButton("Sync now", { repository.sync() })
    }
    EngravedRule()
    access?.let {
        RefusedPart(it)
        ExtrasPart(it)
    }
    found?.takeIf { !it.isEmpty }?.let {
        Part("What is there", trailing = "Last 90 days") { FoundList(it, access) }
    }
    RowSection {
        if (app.sync.log.isNotEmpty()) {
            LastSync(app.sync.log)
            Hairline()
        }
        if (access?.status == HealthStatus.AVAILABLE) {
            LineRow(
                "Change what is shared", { context.open(HealthConnectAccess.manageIntent()) }, detail = "in App permissions",
                showsArrow = false,
            ) { OutMark() }
            Hairline()
        }
        ConfirmButton(
            "Disconnect",
            "Syncing stops. The days already on this phone stay until you erase them. You can take back the permission in Health Connect.",
            { repository.disconnect() }, Modifier.padding(horizontal = margin, vertical = 6.dp),
        )
    }
}

private fun state(app: AppState, access: Access?): String {
    if (app.sync.isSyncing) return "Reading what is new."
    val lastSync = app.sync.lastSync ?: return "Not synced yet."
    val whileClosed = if (access?.syncsWhileClosed != true) "" else " Now and then the app also syncs while it’s closed."
    return "Last synced ${moment(lastSync, app.today)}.$whileClosed"
}

/** The step that solves a problem with Health Connect, where there is one. */
@Composable
fun ProblemFix(problem: AppProblem) {
    val context = LocalContext.current
    when (problem.fix) {
        AppProblem.Fix.INSTALL_HEALTH_CONNECT ->
            QuietButton("Get Health Connect", { context.open(HealthConnectAccess.installIntent(context)) })
        AppProblem.Fix.OPEN_HEALTH_CONNECT ->
            QuietButton("Open Health Connect", { context.open(HealthConnectAccess.manageIntent()) })
        null -> Unit
    }
}

/** The log of the last sync, for whoever wants to know what came from where. */
@Composable
private fun LastSync(log: List<SyncLogEntry>) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    FoldingRow("The last sync", "kind by kind", isOpen, { isOpen = !isOpen }) {
        Column(Modifier.padding(start = margin, end = margin, bottom = 14.dp)) {
            for (entry in log) {
                ValueLine(entry.metric.title, outcome(entry), isThere = entry.outcome == SyncLogEntry.Outcome.LOADED)
                entry.message?.let { Notice(it, Modifier.padding(bottom = 10.dp)) }
            }
        }
    }
}
