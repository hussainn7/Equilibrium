package com.hussainn7.equilibrium.ui.notes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.LargestText
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.tick
import com.hussainn7.equilibrium.ui.shell.DayLabel
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.design.Role as Type

/** Which day the notes are about, with a step to either side. */
@Composable
internal fun DayStepper(day: String, days: ClosedRange<String>, onChange: (String) -> Unit) {
    val today = LocalApp.current.today
    val view = LocalView.current
    fun step(count: Int) {
        view.tick()
        onChange(DayKey.addDays(day, count))
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = margin - 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Step("Day before", isBack = true, isEnabled = day > days.start) { step(-1) }
        AnimatedContent(
            DayLabel.short(DayKey.addDays(day, -1), today), Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, contentAlignment = Alignment.Center, label = "day",
        ) { name -> LargestText(1.6f) { Text(name, Type.SECTION, Modifier.fillMaxWidth(), align = TextAlign.Center) } }
        Step("Day after", isBack = false, isEnabled = day < days.endInclusive) { step(1) }
    }
}

@Composable
private fun Step(label: String, isBack: Boolean, isEnabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp, 52.dp).clickable(null, indication = null, enabled = isEnabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(IconKind.RIGHT, Modifier.alpha(if (isEnabled) 1f else 0.25f).rotate(if (isBack) 180f else 0f)) }
}
