package com.hussainn7.equilibrium.ui.welcome

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.data.Settings
import com.hussainn7.equilibrium.data.health.HealthConnectAccess
import com.hussainn7.equilibrium.data.health.HealthStatus
import com.hussainn7.equilibrium.ui.design.PrimaryButton
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.settings.controls.Notice
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.StepScreen
import com.hussainn7.equilibrium.ui.settings.data.ProblemFix
import com.hussainn7.equilibrium.ui.settings.data.SyncScale
import com.hussainn7.equilibrium.ui.shell.LocalApp

/**
 * From the explanation to what was found. The same screen serves the first run and Settings.
 *
 * @param isFirstRun also offers the demo and a start without data.
 */
@Composable
fun ConnectScreen(isFirstRun: Boolean, finish: () -> Unit) {
    val app = LocalApp.current
    val connecting = rememberConnecting(isUnderWay = isFirstRun && app.settings.isConnected)
    StepScreen(
        "Connect", connecting.currentStage(), stageKey = { it::class },
        // A phone that can't have Health Connect still offers the demo during the first run.
        leadsOn = { isFirstRun || it != Stage.Steps || connecting.access?.status != HealthStatus.MISSING },
        actions = { stage ->
            when (stage) {
                Stage.Steps -> StepsActions(connecting)
                Stage.Reading -> if (!isFirstRun) QuietButton("Go on without waiting", finish)
                is Stage.Found -> PrimaryButton(if (isFirstRun) "Open Today" else "Done", finish)
                Stage.Nothing -> PrimaryButton("Look again", connecting::lookAgain)
                is Stage.Failed -> PrimaryButton("Try again", connecting::read)
            }
            if (isFirstRun && stage !is Stage.Found) DemoButton(finish)
        },
    ) { stage ->
        when (stage) {
            Stage.Steps -> Steps(connecting.access?.status, isFirstRun, finish)
            Stage.Reading -> Reading()
            // After the demo nobody has been asked for the age yet.
            is Stage.Found -> FoundParts(stage.data, connecting.access, asksAge = isFirstRun || app.settings.age == Settings().age)
            Stage.Nothing -> NothingFound(finish.takeIf { isFirstRun })
            is Stage.Failed -> Opening("That didn’t work", stage.problem.message, isNews = true) { ProblemFix(stage.problem) }
        }
    }
}

@Composable
private fun StepsActions(connecting: Connecting) {
    val context = LocalContext.current
    val status = connecting.access?.status
    // This phone can't have it, which the text above explains.
    if (status == HealthStatus.MISSING) return
    refusalWords(connecting.refusal)?.let { Notice(it, Modifier.padding(bottom = 12.dp)) }
    PrimaryButton(
        when {
            status == HealthStatus.NEEDS_UPDATE ->
                if (HealthConnectAccess.isInstalled(context)) "Update Health Connect" else "Get Health Connect"
            connecting.refusal == Refusal.FOR_GOOD -> "Open Health Connect"
            else -> "Allow reading"
        },
        connecting::goOn, enabled = status != null,
    )
}

private fun refusalWords(refusal: Refusal?): String? = when (refusal) {
    null -> null
    Refusal.ONCE -> "Nothing is shared yet. The app needs at least your sleep and heart rate to work anything out."
    Refusal.FOR_GOOD ->
        "Android doesn’t ask a third time. In Health Connect, open App permissions, then Equilibrium, and turn on Allow all."
}

@Composable
private fun Reading() {
    Column {
        Opening(
            "Reading your nights", "The first time can take a minute. Everything is worked out and kept on this phone.", isNews = true,
        )
        SyncScale(LocalApp.current.sync.progress, Modifier.padding(horizontal = margin).padding(top = 10.dp))
    }
}
