package com.hussainn7.equilibrium.ui.settings

import androidx.compose.runtime.Composable
import com.hussainn7.equilibrium.ui.shell.DetailScreen

@Composable
fun SettingsScreen(startsAtAssistant: Boolean = false) = DetailScreen(if (startsAtAssistant) "Answers" else "Settings") {}
