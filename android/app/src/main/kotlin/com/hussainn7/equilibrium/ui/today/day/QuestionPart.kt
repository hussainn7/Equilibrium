package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.JournalEntry
import com.hussainn7.equilibrium.core.model.JournalFactor
import com.hussainn7.equilibrium.ui.design.Chip
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.LocalRepository
import com.hussainn7.equilibrium.ui.shell.Sheet

/**
 * One question in the evening. Recovery is measured tomorrow morning, so the answer is kept
 * with tomorrow.
 */
@Composable
fun QuestionPart(today: String) {
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    val morning = DayKey.addDays(today, 1)
    val entry = LocalApp.current.journal[morning]
    fun save(next: JournalEntry?) {
        if (next == null) repository.clearJournal(morning) else repository.saveJournal(next)
    }
    Part("Anything different today?") {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                if (entry == null) "Your answer is compared with tomorrow’s recovery." else "Saved. Tomorrow’s recovery is compared with it.",
                Role.LABEL, color = palette.ink2,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                for (factor in offered(entry)) {
                    Chip(factor.label, entry != null && factor in entry.factors, { save((entry ?: JournalEntry(morning)).toggled(factor)) })
                }
                val isNothing = entry?.isNothing == true
                Chip("Nothing", isNothing, { save(if (isNothing) null else JournalEntry(morning, note = entry?.note)) })
                QuietButton(
                    "More", { navigator.sheet = Sheet.Notes(morning) },
                    Modifier.semantics { onClick("Open Notes", null) }.padding(horizontal = 8.dp),
                )
            }
        }
    }
}

private val common = listOf(JournalFactor.LATE_MEAL, JournalFactor.ALCOHOL, JournalFactor.STRESS, JournalFactor.SICK)

/** The usual suspects, and whatever else was picked in Notes. */
internal fun offered(entry: JournalEntry?): List<JournalFactor> =
    common + JournalFactor.entries.filter { it !in common && entry != null && it in entry.factors }
