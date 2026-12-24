package com.hussainn7.equilibrium.ui.notes

import androidx.compose.runtime.Composable
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text

@Composable
fun NotesSheet(day: String) = Text(day, Role.SECTION)
