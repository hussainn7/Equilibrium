package com.hussainn7.equilibrium.ui.today

import androidx.compose.runtime.Composable
import com.hussainn7.equilibrium.core.engine.Vital
import com.hussainn7.equilibrium.ui.shell.DetailScreen

@Composable
fun VitalScreen(vital: Vital, day: String) = DetailScreen(vital.label, day) {}
