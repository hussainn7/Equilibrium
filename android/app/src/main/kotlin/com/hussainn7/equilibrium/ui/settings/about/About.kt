package com.hussainn7.equilibrium.ui.settings.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.BuildConfig
import com.hussainn7.equilibrium.ui.design.LineRow
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.settings.PageRow
import com.hussainn7.equilibrium.ui.settings.SettingsPage
import com.hussainn7.equilibrium.ui.settings.controls.Hairline
import com.hussainn7.equilibrium.ui.settings.controls.OutMark
import com.hussainn7.equilibrium.ui.settings.controls.RowSection
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
import com.hussainn7.equilibrium.ui.shell.browse

internal const val SOURCE = "https://github.com/hussainn7/Equilibrium"

@Composable
fun About() {
    RowSection("About") {
        PageRow("How the scores work", SettingsPage.Scores)
        Hairline()
        PageRow("Privacy", SettingsPage.Privacy)
        Hairline()
        WebRow("Source code", "free and open", SOURCE)
        Hairline()
        WebRow("Report a problem", null, "$SOURCE/issues")
        Hairline()
        PageRow("Licences", SettingsPage.Licences, "typeface and libraries")
    }
    Column(Modifier.padding(start = margin, end = margin, top = 22.dp, bottom = 40.dp), Arrangement.spacedBy(8.dp)) {
        SmallPrint(
            "Equilibrium is not a medical device. Its scores are wellness estimates and can’t find or rule out an illness. " +
                "If something worries you, talk to a doctor.",
        )
        SmallPrint("Version ${BuildConfig.VERSION_NAME}. Not made by or connected with Google or Fitbit.")
    }
}

@Composable
private fun WebRow(title: String, detail: String?, address: String) {
    val context = LocalContext.current
    LineRow(
        title, { context.browse(address) }, Modifier.semantics { onClick("Open the browser", null) }, detail, showsArrow = false,
    ) { OutMark() }
}
