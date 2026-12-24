package com.hussainn7.equilibrium.ui.shell

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.LargestText
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.enamel
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.Role as Type

/** The frame of every screen that opens on top of a tab: back, a title, and the day. */
@Composable
fun DetailScreen(title: String, day: String? = null, scroll: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    DetailFrame(title, day, rule = { HeaderRule(scroll) }) {
        // Room at the end, so that the last rule never meets the one of the tab bar.
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Column(Modifier.page().navigationBarsPadding().padding(bottom = 24.dp), content = content)
        }
    }
}

/** The same frame for a screen that scrolls in its own way. */
@Composable
fun DetailFrame(
    title: String,
    day: String? = null,
    rule: @Composable () -> Unit = {},
    showsBack: Boolean = true,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().enamel().imePadding()) {
        Box(contentAlignment = Alignment.BottomCenter) {
            LargestText(1.5f) { Header(title, day, showsBack) }
            rule()
        }
        content()
    }
}

@Composable
private fun Header(title: String, day: String?, showsBack: Boolean) {
    val navigator = LocalNavigator.current
    Row(
        Modifier.statusBarsPadding().page().defaultMinSize(minHeight = 48.dp).padding(horizontal = margin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Both sides are equally wide, so the title stays in the middle.
        Box(Modifier.weight(1f)) {
            if (showsBack) {
                Box(
                    Modifier.size(48.dp).clickable(null, indication = null, role = Role.Button) { navigator.back() }
                        .semantics { contentDescription = "Back" },
                    contentAlignment = Alignment.CenterStart,
                ) { Icon(IconKind.BACK) }
            }
        }
        Text(title, Type.ROW, Modifier.semantics { heading() }, weight = 600, maxLines = 1)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (day != null) Text(DayLabel.short(day, LocalApp.current.today), Type.LABEL, color = palette.ink2, maxLines = 1)
        }
    }
}
