package com.hussainn7.equilibrium.ui.settings.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.PrimaryButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.palette

/** The step that leads on, and in its place what the app waits for once it was pressed. */
@Composable
fun WorkingButton(text: String, busy: String, isWorking: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    if (!isWorking) {
        PrimaryButton(text, onClick, modifier, enabled)
        return
    }
    Row(
        modifier.fillMaxWidth().background(palette.ink.copy(alpha = 0.55f), RoundedCornerShape(9.dp)).defaultMinSize(minHeight = 54.dp)
            .padding(horizontal = 20.dp, vertical = 14.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        WorkingMark(color = palette.enamel)
        Text(busy, Role.ROW, color = palette.enamel, weight = 600)
    }
}
