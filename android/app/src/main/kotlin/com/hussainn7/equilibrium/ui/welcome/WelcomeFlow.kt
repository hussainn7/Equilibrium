package com.hussainn7.equilibrium.ui.welcome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.settings.SettingsPage
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalDay
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.LocalRepository
import com.hussainn7.equilibrium.ui.shell.Navigator
import com.hussainn7.equilibrium.ui.shell.PageStack
import com.hussainn7.equilibrium.ui.shell.Route

/**
 * The first run: what the app does, connecting, and what was found. Android has one source of
 * real data, so nobody has to choose. The demo is one tap away until there is data.
 */
@Composable
fun WelcomeFlow() {
    val repository = LocalRepository.current
    val main = LocalNavigator.current
    val selection = LocalDay.current
    val today = LocalApp.current.today
    val wasConnected = LocalApp.current.settings.isConnected
    val navigator = rememberSaveable(saver = Navigator.Saver) {
        // Someone who closed the app while it was reading goes on from there.
        Navigator().apply { if (wasConnected) open(Route.Setting(SettingsPage.Connect)) }
    }
    val finish = {
        main.reset()
        selection.select(today, today)
        repository.dismissProblem()
        repository.updateSettings { it.copy(onboarded = true) }
        Unit
    }
    PageStack(navigator) {
        entry<Route.Root> { IntroScreen(onNext = { navigator.open(Route.Setting(SettingsPage.Connect)) }, finish) }
        entry<Route.Setting> { ConnectScreen(isFirstRun = true, finish) }
    }
}

@Composable
internal fun DemoButton(finish: () -> Unit) {
    val repository = LocalRepository.current
    var isStarting by remember { mutableStateOf(false) }
    QuietButton(
        "Look around with demo\u00A0data",
        {
            isStarting = true
            repository.startDemo().invokeOnCompletion { finish() }
        },
        enabled = !isStarting,
    )
}
