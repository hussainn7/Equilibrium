package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.LargestText
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.ThatFits
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.shell.DayLabel
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Route
import com.hussainn7.equilibrium.ui.shell.page
import com.hussainn7.equilibrium.ui.design.Role as Type

/**
 * The day, how old the data is, and the way to the settings. Stays in place while scrolling.
 *
 * @param pull how far the page is pulled down, 0…1: the line grows until letting go updates.
 */
@Composable
fun DayHeader(day: String, isStale: Boolean, isScrolled: Boolean, pull: () -> Float, onPick: () -> Unit, onToday: () -> Unit) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val rule by animateFloatAsState(if (isScrolled) 1f else 0f, tween(200), label = "rule")
    Box(contentAlignment = Alignment.BottomCenter) {
        LargestText(1.3f) {
            Row(
                Modifier.statusBarsPadding().page().padding(start = margin, end = 12.dp).defaultMinSize(minHeight = 50.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.defaultMinSize(minHeight = 48.dp)
                        .clickable(null, indication = null, onClickLabel = "Pick another day", role = Role.Button, onClick = onPick)
                        .semantics { contentDescription = spokenDay(day, app.today) },
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(DayLabel.dated(day), Type.ROW, Modifier.clearAndSetSemantics {}, weight = 600, maxLines = 1)
                    Icon(IconKind.DOWN)
                }
                Box(Modifier.weight(1f).padding(start = 12.dp), contentAlignment = Alignment.CenterEnd) {
                    if (day == app.today) Status(isStale) else QuietButton("Back to today", onToday)
                }
                Box(
                    Modifier.padding(start = 6.dp).size(48.dp).clickable(null, indication = null, role = Role.Button) { navigator.open(Route.Settings) }
                        .semantics { contentDescription = "Settings" },
                    contentAlignment = Alignment.Center,
                ) { Icon(IconKind.SETTINGS, color = palette.ink2) }
            }
        }
        EngravedRule(Modifier.graphicsLayer { alpha = rule })
        Progress(pull)
    }
}

@Composable
private fun Status(isStale: Boolean) {
    val app = LocalApp.current
    val lastSync = app.sync.lastSync
    when {
        app.sync.isSyncing -> Text("Updating", Type.LABEL, color = palette.ink2, maxLines = 1)
        app.settings.isDemo -> Text("Demo data", Type.LABEL, color = palette.ink2, maxLines = 1)
        lastSync != null && app.hasData -> {
            val time = moment(lastSync, app.today)
            val color = if (isStale) palette.ink else palette.ink2
            ThatFits(
                { Text("Data from $time", Type.LABEL, color = color, maxLines = 1) },
                { Text(time.replaceFirstChar(Char::uppercaseChar), Type.LABEL, color = color, maxLines = 1) },
            )
        }
    }
}

/** A steel line along the lower edge instead of a spinner. */
@Composable
private fun Progress(pull: () -> Float) {
    val app = LocalApp.current
    val isSyncing = app.sync.isSyncing
    val done = app.sync.progress?.fraction?.toFloat() ?: 0f
    val shown by animateFloatAsState(done.coerceAtLeast(0.06f), tween(300), label = "progress")
    val steel = palette.steel
    Spacer(
        Modifier.fillMaxWidth().height(2.dp).then(
            if (!isSyncing) Modifier else Modifier.semantics {
                contentDescription = "Updating"
                progressBarRangeInfo = ProgressBarRangeInfo(done, 0f..1f)
            },
        ).drawBehind {
            val width = if (isSyncing) shown else pull()
            if (width > 0) drawRect(steel, size = Size(size.width * width.coerceAtMost(1f), size.height))
        },
    )
}
