package com.hussainn7.equilibrium.ui.settings

import androidx.compose.runtime.Composable
import com.hussainn7.equilibrium.ui.design.LineRow
import com.hussainn7.equilibrium.ui.settings.about.About
import com.hussainn7.equilibrium.ui.settings.assistant.AssistantSummary
import com.hussainn7.equilibrium.ui.settings.controls.Hairline
import com.hussainn7.equilibrium.ui.settings.controls.RowSection
import com.hussainn7.equilibrium.ui.settings.data.label
import com.hussainn7.equilibrium.ui.settings.data.syncWords
import com.hussainn7.equilibrium.ui.settings.files.YourData
import com.hussainn7.equilibrium.ui.settings.you.AboutYou
import com.hussainn7.equilibrium.ui.settings.you.Look
import com.hussainn7.equilibrium.ui.shell.DetailScreen
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Route

/** Every row says what is set, so most visits need no second tap. */
@Composable
fun SettingsScreen() {
    DetailScreen("Settings") {
        SourceSummary()
        AssistantSummary()
        AboutYou()
        Look()
        YourData()
        About()
    }
}

@Composable
private fun SourceSummary() {
    val app = LocalApp.current
    RowSection("Where your data comes from") {
        PageRow(app.settings.source.label, SettingsPage.Source, app.syncWords())
        if (!app.settings.isConnected) {
            Hairline()
            PageRow("Connect my data", SettingsPage.Connect)
        }
    }
}

/** A row that opens a page of Settings. */
@Composable
fun PageRow(title: String, page: SettingsPage, detail: String? = null) {
    val navigator = LocalNavigator.current
    LineRow(title, { navigator.open(Route.Setting(page)) }, detail = detail)
}
