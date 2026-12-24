package com.hussainn7.equilibrium.ui.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.hussainn7.equilibrium.core.engine.Words
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.JournalEntry
import com.hussainn7.equilibrium.core.model.JournalFactor
import com.hussainn7.equilibrium.ui.design.Chip
import com.hussainn7.equilibrium.ui.design.isLargeText
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.tick
import com.hussainn7.equilibrium.ui.settings.controls.EntryField
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
import com.hussainn7.equilibrium.ui.settings.controls.aboveKeyboard
import com.hussainn7.equilibrium.ui.settings.controls.oneParagraph
import com.hussainn7.equilibrium.ui.shell.AppState
import com.hussainn7.equilibrium.ui.shell.DayLabel
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** The chips and the free line of one day. Every tap is saved. */
@Composable
internal fun DayNotes(day: String) {
    val app = LocalApp.current
    val repository = LocalRepository.current
    val view = LocalView.current
    val entry = app.journal[day]
    // Whoever says that nothing was different keeps that answer when the line is emptied again.
    var saidNone by rememberSaveable { mutableStateOf(entry?.isNothing == true) }
    val line = rememberTextFieldState(entry?.note.orEmpty())
    SavesLine(line, entry?.note.orEmpty()) { text -> repository.editJournal(day) { it.withLine(day, text, saidNone) } }

    Opening(question(day, app.today), remember(app, day) { app.comparison(day) })
    FlowRow(Modifier.padding(horizontal = margin), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
        for (factor in JournalFactor.entries) {
            Chip(
                factor.label, entry != null && factor in entry.factors,
                {
                    view.tick()
                    saidNone = false
                    repository.editJournal(day) { (it ?: JournalEntry(day)).toggled(factor) }
                },
            )
        }
        // A day without any of them is what the others are compared with.
        val isNone = entry?.factors?.isEmpty() == true
        Chip(
            "None of these", isNone,
            {
                view.tick()
                saidNone = !isNone
                repository.editJournal(day) { it.withNoneToggled(day) }
            },
        )
    }
    Column(Modifier.aboveKeyboard().padding(horizontal = margin, vertical = 26.dp), Arrangement.spacedBy(10.dp)) {
        EntryField(
            "Anything else", if (isLargeText) "Late flight" else "New mattress, late flight, a wedding", line,
            limit = remember { oneParagraph(LONGEST) },
        )
        SmallPrint("This line is only for you. It is never sent to an AI.")
    }
}

/** Saves the line after a pause, and at once when the day, the sheet or the app is left. */
@Composable
private fun SavesLine(line: TextFieldState, stored: String, onSave: (String) -> Unit) {
    var known by remember { mutableStateOf(stored) }
    val save by rememberUpdatedState {
        val text = line.text.trim().toString()
        if (text != known) {
            known = text
            onSave(text)
        }
    }
    LaunchedEffect(stored) {
        // Something else changed the line, such as an added file. What is being typed goes first.
        if (stored != known && line.text.trim().toString() == known) line.setTextAndPlaceCursorAtEnd(stored)
        known = stored
    }
    LaunchedEffect(line) {
        snapshotFlow { line.text.toString() }.collectLatest {
            delay(600)
            save()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { save() }
    DisposableEffect(Unit) { onDispose { save() } }
}

/** @param keepsNone "none of these" was answered, so the day stays answered without a line. */
internal fun JournalEntry?.withLine(day: String, text: String, keepsNone: Boolean): JournalEntry? =
    (this ?: JournalEntry(day)).copy(note = text.ifEmpty { null }).takeUnless { it.isNothing && !keepsNone }

/** A second tap takes the answer back, unless a line still says something about the day. */
internal fun JournalEntry?.withNoneToggled(day: String): JournalEntry? =
    if (this?.isNothing == true) null else JournalEntry(day, note = this?.note)

internal fun question(day: String, today: String): String = when (DayKey.addDays(day, -1)) {
    today -> "Anything different today?"
    DayKey.addDays(today, -1) -> "Anything different yesterday?"
    else -> "Anything different that day?"
}

private fun AppState.comparison(day: String): String {
    if (day > today) return "Your answer is compared with tomorrow’s recovery."
    val morning = if (day == today) "this morning" else "the next morning"
    val summary = summary(day)
    val recovery = summary?.recovery ?: return "There is no recovery for $morning to compare it with."
    val words = Words.recovery(summary, usual(day) { it.recovery?.score?.toDouble() }).takeIf { it != "out of 100" }
    val value = if (settings.hideScores) words ?: "recorded" else listOfNotNull("${recovery.score}", words).joinToString(", ")
    return "Your recovery $morning was $value."
}

private const val LONGEST = 200
