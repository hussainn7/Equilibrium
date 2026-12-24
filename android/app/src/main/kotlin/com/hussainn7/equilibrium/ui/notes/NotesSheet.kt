package com.hussainn7.equilibrium.ui.notes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.enamel
import com.hussainn7.equilibrium.ui.shell.HeaderRule
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.SheetHeader
import com.hussainn7.equilibrium.ui.shell.page

/**
 * What was different the day before a night, and what that has meant for recovery so far.
 *
 * An entry is stored under the morning after, because that is the recovery it belongs to.
 * On screen it is named after the day it is about.
 */
@Composable
fun NotesSheet(day: String, close: () -> Unit) {
    val app = LocalApp.current
    val days = remember(app.summaries, app.journal, app.today) { notedDays(app.summaries.keys, app.journal.keys, app.today) }
    var shown by rememberSaveable { mutableStateOf(day) }
    val current = shown.coerceIn(days)
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxHeight().enamel().imePadding()) {
        SheetHeader("Notes", close)
        HeaderRule(scroll)
        Column(Modifier.verticalScroll(scroll)) {
            Column(Modifier.page().navigationBarsPadding()) {
                DayStepper(current, days) { shown = it }
                EngravedRule()
                key(current) { DayNotes(current) }
                EngravedRule()
                NotesOverview()
            }
        }
    }
}

/** From the first day there is anything about, to tomorrow: today is already the day before a night. */
internal fun notedDays(days: Set<String>, journal: Set<String>, today: String): ClosedRange<String> {
    val first = listOfNotNull(days.minOrNull(), journal.minOrNull()).minOrNull() ?: DayKey.addDays(today, -30)
    return minOf(first, today)..DayKey.addDays(today, 1)
}
