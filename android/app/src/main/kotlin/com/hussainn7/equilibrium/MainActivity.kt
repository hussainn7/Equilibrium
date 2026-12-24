package com.hussainn7.equilibrium

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hussainn7.equilibrium.data.AppRepository
import com.hussainn7.equilibrium.data.Theme
import com.hussainn7.equilibrium.ui.design.EquilibriumTheme
import com.hussainn7.equilibrium.ui.design.enamel
import com.hussainn7.equilibrium.ui.shell.AppState
import com.hussainn7.equilibrium.ui.shell.DayLabel
import com.hussainn7.equilibrium.ui.shell.DaySelection
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalDay
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.LocalRepository
import com.hussainn7.equilibrium.ui.shell.MainScreen
import com.hussainn7.equilibrium.ui.shell.Navigator
import com.hussainn7.equilibrium.ui.welcome.WelcomeFlow

class MainActivity : ComponentActivity() {
    private val repository get() = (application as EquilibriumApp).repository

    /** Where a widget or notification wants to go; `equilibrium://sleep` and so on. */
    private var link by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) link = intent.link()
        setContent { Root(repository, link) { link = null } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        link = intent.link()
    }

    override fun onStart() {
        super.onStart()
        DayLabel.is24Hour = DateFormat.is24HourFormat(this)
        repository.refresh()
    }

    private fun Intent.link(): String? = data?.takeIf { it.scheme == "equilibrium" }?.host

    @Composable
    private fun Root(repository: AppRepository, link: String?, onLinkOpened: () -> Unit) {
        val isLoading by repository.isLoading.collectAsStateWithLifecycle()
        val app = appState(repository)
        val dark = when (app.settings.theme) {
            Theme.SYSTEM -> isSystemInDarkTheme()
            Theme.LIGHT -> false
            Theme.DARK -> true
        }
        LaunchedEffect(dark) {
            val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            enableEdgeToEdge(bars, bars)
        }
        val navigator = rememberSaveable(saver = Navigator.Saver) { Navigator() }
        LaunchedEffect(link, app.settings.onboarded, isLoading) {
            if (link != null && app.settings.onboarded && !isLoading) {
                navigator.open(link, app.today)
                onLinkOpened()
            }
        }
        EquilibriumTheme(dark) {
            CompositionLocalProvider(
                LocalRepository provides repository, LocalApp provides app, LocalNavigator provides navigator,
                LocalDay provides remember { DaySelection() },
            ) {
                // Reading the days takes a moment; an empty housing is calmer than a spinner.
                Box(Modifier.fillMaxSize().enamel()) {
                    if (!isLoading) {
                        Crossfade(app.settings.onboarded, animationSpec = tween(250), label = "welcome") {
                            if (it) MainScreen() else WelcomeFlow()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun appState(repository: AppRepository): AppState {
    val settings by repository.settings.collectAsStateWithLifecycle()
    val summaries by repository.summaries.collectAsStateWithLifecycle()
    val journal by repository.journal.collectAsStateWithLifecycle()
    val sync by repository.sync.collectAsStateWithLifecycle()
    val problem by repository.problem.collectAsStateWithLifecycle()
    val today by repository.today.collectAsStateWithLifecycle()
    return remember(settings, summaries, journal, sync, problem, today) {
        AppState(settings, summaries, journal, sync, problem, today)
    }
}
