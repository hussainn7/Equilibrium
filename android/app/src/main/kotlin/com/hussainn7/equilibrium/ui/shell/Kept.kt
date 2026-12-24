package com.hussainn7.equilibrium.ui.shell

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext

/**
 * Something worked out from all days, away from the main thread. It is kept while the app
 * runs, so a tab one comes back to is there on the first frame and in its old place.
 */
class Kept<T : Any>(private val make: (AppState) -> T) {
    private var source: AppState? = null
    private var value by mutableStateOf<T?>(null)

    /** Null only until the first one is ready. */
    @Composable
    fun current(): T? {
        val app = LocalApp.current
        LaunchedEffect(app.summaries, app.journal, app.today) {
            if (source?.hasSameDays(app) == true) return@LaunchedEffect
            value = withContext(Dispatchers.Default) { make(app) }
            source = app
        }
        return value
    }

    private fun AppState.hasSameDays(other: AppState) =
        summaries == other.summaries && journal == other.journal && today == other.today
}

/** A tap on the tab that is already open leads back to the top. */
@Composable
fun ScrollsToTop(scroll: ScrollState) {
    val navigator = LocalNavigator.current
    LaunchedEffect(navigator, scroll) {
        snapshotFlow { navigator.reselected }.drop(1).collect { scroll.animateScrollTo(0) }
    }
}
