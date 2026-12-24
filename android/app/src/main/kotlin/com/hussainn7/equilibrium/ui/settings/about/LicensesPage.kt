package com.hussainn7.equilibrium.ui.settings.about

import androidx.annotation.RawRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.R
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.settings.controls.FoldingRow
import com.hussainn7.equilibrium.ui.settings.controls.Hairline
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.RowSection
import com.hussainn7.equilibrium.ui.settings.controls.Statements
import com.hussainn7.equilibrium.ui.shell.DetailScreen
import com.hussainn7.equilibrium.ui.shell.browse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What other people made that this app is built with. */
@Composable
fun LicensesPage() {
    val context = LocalContext.current
    DetailScreen("Licenses") {
        Opening(
            "Made with the work of others",
            "The lettering is National Park, drawn after the routed wooden signs in US national parks by Andrea Herstowski and " +
                "Ben Hoepner.",
        )
        EngravedRule()
        Part("Libraries") {
            Statements(
                "AndroidX, Jetpack Compose and Health Connect, by the Android Open Source Project",
                "Kotlin, coroutines and serialization, by JetBrains",
                "Okio, by Square",
                "Guava and parts of Firebase, by Google",
                "ML Kit and Google Play services, by Google",
            )
        }
        RowSection {
            License("SIL Open Font License", "the typeface", R.raw.ofl)
            Hairline()
            License("Apache License 2.0", "the libraries except ML Kit", R.raw.apache_license)
        }
        Part("ML Kit") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Runs the model on phones that have one. It isn’t open source and comes under terms of its own.", Role.REASON)
                QuietButton("Read Google’s terms", { context.browse("https://developers.google.com/ml-kit/terms") })
            }
        }
    }
}

@Composable
private fun License(name: String, covers: String, @RawRes file: Int) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val resources = LocalResources.current
    FoldingRow(name, covers, isOpen, { isOpen = !isOpen }) {
        val text by produceState("") {
            value = withContext(Dispatchers.IO) { flowing(resources.openRawResource(file).use { it.readBytes().decodeToString() }) }
        }
        Text(text, Role.AXIS, Modifier.padding(start = margin, end = margin, top = 6.dp, bottom = 24.dp), color = palette.ink2)
    }
}

/** These files break their lines after 80 characters. Only their paragraphs are kept. */
internal fun flowing(text: String): String = text.replace("\r\n", "\n").split(Regex("\n\\s*\n"))
    .map { paragraph ->
        paragraph.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("---") }
            // Headings are in capitals and keep a line of their own.
            .fold("") { whole, line -> whole + line + if (line == line.uppercase()) "\n" else " " }.trim()
    }
    .filter { it.isNotEmpty() }
    .joinToString("\n\n")
