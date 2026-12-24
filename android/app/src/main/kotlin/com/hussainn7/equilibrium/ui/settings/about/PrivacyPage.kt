package com.hussainn7.equilibrium.ui.settings.about

import androidx.compose.runtime.Composable
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.settings.PageRow
import com.hussainn7.equilibrium.ui.settings.SettingsPage
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.shell.DetailScreen

/** The promises of PRIVACY.md, short enough to be read. */
@Composable
fun PrivacyPage() {
    DetailScreen("Privacy") {
        Opening(
            "Your data stays on your phone",
            "No account, no server, no ads, no tracking. The people who make this app never receive your data.",
        )
        EngravedRule()
        Paragraph(
            "What is read",
            "Sleep, heart, breathing, temperature, activity and workouts, from Health Connect and only after you allowed it. " +
                "Nothing is ever written back.",
        )
        Paragraph(
            "Where it is kept",
            "In the app’s own storage. Health data is left out of backups, because it can be read again. Your notes are included, " +
                "because they can’t. Sign-ins and AI keys are encrypted with a key that only this phone holds.",
        )
        Paragraph(
            "When something leaves this phone",
            "Your numbers only do when you connect an AI outside this phone yourself, open a question in another assistant, or " +
                "share an export. You can read the exact text first. AI on this phone uses a library from Google. It sends Google " +
                "technical diagnostics, never your questions or your data.",
        )
        Paragraph(
            "Getting rid of it",
            "“Erase everything” removes all data, keys and sign-ins. The permission to read can be taken back in Health Connect " +
                "at any time.",
        )
        PageRow("Erase everything", SettingsPage.Erase)
        EngravedRule()
    }
}

@Composable
internal fun Paragraph(title: String, text: String) = Part(title) { Text(text, Role.REASON) }
