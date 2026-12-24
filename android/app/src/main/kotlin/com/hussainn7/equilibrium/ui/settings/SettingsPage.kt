package com.hussainn7.equilibrium.ui.settings

import androidx.compose.runtime.Composable
import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.ui.ask.HandoffPage
import com.hussainn7.equilibrium.ui.settings.about.LicensesPage
import com.hussainn7.equilibrium.ui.settings.about.PrivacyPage
import com.hussainn7.equilibrium.ui.settings.about.ScoresPage
import com.hussainn7.equilibrium.ui.settings.assistant.ChoicePage
import com.hussainn7.equilibrium.ui.settings.assistant.ChoicesPage
import com.hussainn7.equilibrium.ui.settings.assistant.ModelsPage
import com.hussainn7.equilibrium.ui.settings.assistant.SentPage
import com.hussainn7.equilibrium.ui.settings.data.SourcePage
import com.hussainn7.equilibrium.ui.settings.files.ErasePage
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalDay
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.welcome.ConnectScreen
import kotlinx.serialization.Serializable

/** Everything that opens from Settings. Ask and the first run lead to some of it as well. */
@Serializable
sealed interface SettingsPage {
    @Serializable
    data object Source : SettingsPage

    @Serializable
    data object Connect : SettingsPage

    @Serializable
    data object Erase : SettingsPage

    @Serializable
    data object Scores : SettingsPage

    @Serializable
    data object Privacy : SettingsPage

    @Serializable
    data object Licenses : SettingsPage

    /** Who writes the words. */
    @Serializable
    data object Choices : SettingsPage

    @Serializable
    data class Choice(val choice: AiChoice) : SettingsPage

    @Serializable
    data object Models : SettingsPage

    @Serializable
    data object Sent : SettingsPage

    /** Takes a question about [day] to another app. */
    @Serializable
    data class Handoff(val day: String, val question: String) : SettingsPage
}

@Composable
fun SettingsPageScreen(page: SettingsPage) = when (page) {
    SettingsPage.Source -> SourcePage()
    SettingsPage.Connect -> {
        val navigator = LocalNavigator.current
        val selection = LocalDay.current
        val today = LocalApp.current.today
        ConnectScreen(isFirstRun = false, finish = {
            selection.select(today, today)
            navigator.back()
        })
    }
    SettingsPage.Erase -> ErasePage()
    SettingsPage.Scores -> ScoresPage()
    SettingsPage.Privacy -> PrivacyPage()
    SettingsPage.Licenses -> LicensesPage()
    SettingsPage.Choices -> ChoicesPage()
    is SettingsPage.Choice -> ChoicePage(page.choice)
    SettingsPage.Models -> ModelsPage()
    SettingsPage.Sent -> SentPage()
    is SettingsPage.Handoff -> HandoffPage(page.day, page.question)
}
