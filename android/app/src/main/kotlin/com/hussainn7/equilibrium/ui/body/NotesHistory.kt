package com.hussainn7.equilibrium.ui.body

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.JournalEntry
import com.hussainn7.equilibrium.core.model.JournalFactor
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.LineRow
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.pressable
import com.hussainn7.equilibrium.ui.shell.DayLabel
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Sheet

/** The latest notes. A row opens the notes of that day. */
@Composable
fun NotesHistory(notes: List<JournalEntry>) {
    val today = LocalApp.current.today
    val navigator = LocalNavigator.current
    Part("Your notes", trailing = if (notes.size == 1) "1 day" else "${notes.size} days") {
        Column {
            for (entry in notes.take(5)) {
                Rule()
                Column(
                    Modifier.fillMaxWidth().pressable({ navigator.sheet = Sheet.Notes(entry.date) }, "Open the notes of that day")
                        .padding(vertical = 11.dp),
                    Arrangement.spacedBy(2.dp),
                ) {
                    Text(noteWords(entry), Role.ROW, weight = 600)
                    // An entry is kept under the morning after the day it is about.
                    Text(DayLabel.short(DayKey.addDays(entry.date, -1), today), Role.LABEL, color = palette.ink2)
                }
            }
        }
    }
    LineRow("All your notes", { navigator.sheet = Sheet.Notes(today) })
    EngravedRule()
}

/** "Alcohol, late meal, dinner with friends". */
internal fun noteWords(entry: JournalEntry): String =
    (JournalFactor.entries.filter { it in entry.factors }.map { it.words } + listOfNotNull(entry.note?.takeIf { it.isNotBlank() }))
        .joinToString(", ").replaceFirstChar(Char::uppercaseChar)
