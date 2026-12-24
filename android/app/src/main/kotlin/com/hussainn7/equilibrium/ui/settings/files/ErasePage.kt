package com.hussainn7.equilibrium.ui.settings.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.PrimaryButton
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.settings.about.Paragraph
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.Statements
import com.hussainn7.equilibrium.ui.settings.controls.StepScreen
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.LocalRepository

/** A screen of its own is the confirmation: it says what goes and what stays. */
@Composable
fun ErasePage() {
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val days by repository.days.collectAsStateWithLifecycle()
    val app = LocalApp.current
    var isErasing by remember { mutableStateOf(false) }
    StepScreen(
        "Erase everything", Unit,
        actions = {
            PrimaryButton(
                "Erase everything",
                {
                    // The first run takes over once the settings are gone.
                    isErasing = true
                    ExportedFiles.removeAll(context)
                    repository.wipe()
                },
                enabled = !isErasing,
            )
            QuietButton("Keep it", { navigator.back() })
        },
    ) {
        Opening("Start from nothing?", "This can’t be undone. Export a file first if you want to keep your notes.")
        EngravedRule()
        Part("What goes") {
            val counts = if (app.settings.isDemo) 0 to 0 else days.size to app.journal.size
            Statements(*goes(counts.first, counts.second))
        }
        Paragraph(
            "What stays",
            "Your data in Google Health and Health Connect. Equilibrium only ever had a copy. Its permission to read stays as well, " +
                "until you take it back in Health Connect.",
        )
    }
}

internal fun goes(days: Int, notes: Int): Array<String> {
    fun count(n: Int) = if (n == 1) "1 day" else "$n days"
    return arrayOf(
        if (days > 0) "${count(days)} of data and their scores" else "All days and scores",
        if (notes > 0) "Your notes on ${count(notes)}" else "All notes",
        "Sign-ins and AI keys",
        "Your settings",
    )
}
