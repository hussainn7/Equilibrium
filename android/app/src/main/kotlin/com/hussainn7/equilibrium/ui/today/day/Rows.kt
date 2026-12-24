package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.hussainn7.equilibrium.core.engine.Words
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.LineRow
import com.hussainn7.equilibrium.ui.design.VitalsGlyph
import com.hussainn7.equilibrium.ui.design.deviation
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Route
import com.hussainn7.equilibrium.ui.shell.Sheet

/** Every vital as a bubble between two lines, and how many are as usual. */
@Composable
fun VitalsRow(page: DayPage) {
    val navigator = LocalNavigator.current
    val measured = remember(page) { page.day?.vitals.orEmpty().filter { it.value != null } }
    val words = when {
        measured.isNotEmpty() -> Words.vitals(measured)
        page.isWaiting -> "Not in yet"
        else -> if (page.isToday) "None last night" else "None that night"
    }
    Column {
        LineRow("Vitals", { navigator.open(Route.Vitals(page.key)) }, detail = words, showsArrow = page.day != null, isEnabled = page.day != null) {
            if (measured.any { it.deviation != null }) VitalsGlyph(measured.map { it.deviation })
        }
        EngravedRule()
    }
}

@Composable
fun AskRow(page: DayPage) {
    val navigator = LocalNavigator.current
    Column {
        LineRow(
            if (page.isToday) "Ask about today" else "Ask about this day",
            { navigator.sheet = Sheet.Ask(page.key, Sheet.Topic.TODAY) }, isEnabled = page.day != null,
        ) { Icon(IconKind.ASK, color = palette.ink2) }
        EngravedRule()
    }
}
