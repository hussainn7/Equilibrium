package com.hussainn7.equilibrium.ui.ask

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.hussainn7.equilibrium.ui.settings.SettingsPageScreen
import com.hussainn7.equilibrium.ui.shell.Navigator
import com.hussainn7.equilibrium.ui.shell.PageStack
import com.hussainn7.equilibrium.ui.shell.Route
import com.hussainn7.equilibrium.ui.shell.Sheet

/**
 * Questions about one day. The pages about models open inside the sheet, so the way back
 * leads to the question.
 */
@Composable
fun AskSheet(day: String, topic: Sheet.Topic, close: () -> Unit) {
    val navigator = rememberSaveable(saver = Navigator.Saver) { Navigator() }
    PageStack(navigator, Modifier.fillMaxHeight()) {
        entry<Route.Root> { AskScreen(day, topic, close) }
        entry<Route.Setting> { SettingsPageScreen(it.page) }
    }
}
