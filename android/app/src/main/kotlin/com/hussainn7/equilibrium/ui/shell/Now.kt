package com.hussainn7.equilibrium.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.hussainn7.equilibrium.data.AppClock
import kotlinx.coroutines.delay
import java.time.Instant

/** The time, new every minute and whenever the app comes back to the front. */
@Composable
fun rememberNow(): State<Instant> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(AppClock.now(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                value = AppClock.now()
                delay(MINUTE - value.toEpochMilli() % MINUTE)
            }
        }
    }
}

private const val MINUTE = 60_000L
