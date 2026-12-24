package com.hussainn7.equilibrium.ui.today.day

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.data.AppProblem
import com.hussainn7.equilibrium.data.health.HealthConnectAccess
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.pressable
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.LocalRepository
import com.hussainn7.equilibrium.ui.shell.Route
import com.hussainn7.equilibrium.ui.design.Role as Type

/** Something went wrong: what, and the step that solves it. As calm as everything else. */
@Composable
fun ProblemNotice(problem: AppProblem, modifier: Modifier = Modifier) {
    val repository = LocalRepository.current
    val context = LocalContext.current
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = margin, end = 12.dp)) {
            Text(
                problem.message, Type.LABEL,
                Modifier.weight(1f).padding(top = 14.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
            Box(
                Modifier.size(48.dp).clickable(null, indication = null, role = Role.Button) { repository.dismissProblem() }
                    .semantics { contentDescription = "Hide this message" },
                contentAlignment = Alignment.Center,
            ) { Icon(IconKind.CLOSE, color = palette.ink2, scale = 0.8f) }
        }
        val pad = Modifier.padding(start = margin, bottom = 4.dp)
        when (problem.fix) {
            AppProblem.Fix.INSTALL_HEALTH_CONNECT ->
                QuietButton("Get Health Connect", { context.open(HealthConnectAccess.installIntent(context)) }, pad)
            AppProblem.Fix.OPEN_HEALTH_CONNECT ->
                QuietButton("Open Health Connect", { context.open(HealthConnectAccess.manageIntent()) }, pad)
            null -> QuietButton("Try again", { repository.sync() }, pad)
        }
        EngravedRule()
    }
}

/** Some phones come without a store or without the settings page. */
private fun Context.open(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "This phone has no app for that.", Toast.LENGTH_LONG).show()
    }
}

/** Made-up numbers have to say so. */
@Composable
fun DemoNotice(modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    val steel = palette.steel
    Column(modifier) {
        Box(
            Modifier.fillMaxWidth().pressable({ navigator.open(Route.Settings) }).defaultMinSize(minHeight = 52.dp)
                .padding(horizontal = margin, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                buildAnnotatedString {
                    append("This is demo data. ")
                    withStyle(SpanStyle(steel, fontWeight = FontWeight(600))) { append("Connect yours") }
                },
                Type.LABEL, color = palette.ink2,
            )
        }
        EngravedRule()
    }
}

/** What suits the rest of the day, on its own because it is the one thing to do. */
@Composable
fun ActionPart(text: String, modifier: Modifier = Modifier) {
    val end = text.indexOf(". ")
    Column(modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = margin, vertical = 20.dp).semantics(mergeDescendants = true) {}) {
            if (end > 0) Text(text.take(end + 1), Type.REASON)
            Text(text.drop(end + 1).trimStart(), Type.REASON, weight = 600)
        }
        EngravedRule()
    }
}

/** Before the first day has arrived. */
@Composable
fun FirstSteps(modifier: Modifier = Modifier) {
    val app = LocalApp.current
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    if (app.sync.isSyncing) return
    Column(modifier.padding(horizontal = margin).padding(top = 18.dp)) {
        if (app.settings.isConnected) QuietButton("Look again", { repository.sync() })
        QuietButton("Connections", { navigator.open(Route.Settings) })
    }
}
