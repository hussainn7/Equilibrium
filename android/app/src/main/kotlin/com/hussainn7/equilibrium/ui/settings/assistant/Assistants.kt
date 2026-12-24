package com.hussainn7.equilibrium.ui.settings.assistant

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hussainn7.equilibrium.EquilibriumApp
import com.hussainn7.equilibrium.ai.Assistant
import com.hussainn7.equilibrium.ai.AssistantState
import com.hussainn7.equilibrium.core.ai.AiChoice

@Composable
fun currentAssistant(): Assistant = (LocalContext.current.applicationContext as EquilibriumApp).assistant

@Composable
fun Assistant.current(): State<AssistantState> = state.collectAsStateWithLifecycle()

/**
 * Looks again for the model on this phone, which can arrive while the app is closed.
 * Google's library reports to Google when it is used, so it is left alone while someone else
 * does the writing.
 */
@Composable
fun KeepOnDeviceCurrent(assistant: Assistant, choice: AiChoice) {
    LifecycleResumeEffect(choice) {
        if (choice == AiChoice.ON_DEVICE) assistant.refreshStatus()
        onPauseOrDispose {}
    }
}
