package com.hussainn7.equilibrium.ui.settings.you

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.data.Theme
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.settings.controls.Choices
import com.hussainn7.equilibrium.ui.settings.controls.RowSection
import com.hussainn7.equilibrium.ui.settings.controls.SwitchRow
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalRepository

@Composable
fun Look() {
    val settings = LocalApp.current.settings
    val repository = LocalRepository.current
    RowSection("Look") {
        Choices(
            listOf(Theme.SYSTEM to "Like phone", Theme.LIGHT to "Light", Theme.DARK to "Dark"), settings.theme,
            { theme -> repository.updateSettings { it.copy(theme = theme) } },
            Modifier.padding(start = margin, end = margin, top = 12.dp, bottom = 8.dp),
        )
        SwitchRow(
            "Words instead of scores", "“Above usual” in place of a number. Nothing is lost, you can switch back at any time.",
            settings.hideScores, { isOn -> repository.updateSettings { it.copy(hideScores = isOn) } },
        )
    }
}
