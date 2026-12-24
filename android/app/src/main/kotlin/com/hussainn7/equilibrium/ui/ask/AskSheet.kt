package com.hussainn7.equilibrium.ui.ask

import androidx.compose.runtime.Composable
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.shell.Sheet

@Composable
fun AskSheet(day: String, topic: Sheet.Topic) = Text("$day $topic", Role.SECTION)
