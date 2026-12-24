package com.hussainn7.equilibrium.ui.shell

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.enamel
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import android.text.format.DateFormat as AndroidDateFormat

/** The frame of every screen that opens on top of a tab: back, a title, and the day. */
@Composable
fun DetailScreen(title: String, day: String? = null, scroll: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    val navigator = LocalNavigator.current
    Column(Modifier.fillMaxSize().enamel()) {
        Box(
            Modifier.fillMaxWidth().background(palette.lit).statusBarsPadding().defaultMinSize(minHeight = 48.dp).padding(horizontal = margin),
            contentAlignment = Alignment.Center,
        ) {
            Text(title, Role.ROW, Modifier.padding(horizontal = 56.dp).semantics { heading() }, weight = 600, maxLines = 1)
            Box(
                Modifier.align(Alignment.CenterStart).size(48.dp).clickable(null, indication = null) { navigator.back() }
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.CenterStart,
            ) { Icon(IconKind.BACK) }
            if (day != null) {
                Text(DayLabel.short(day, LocalApp.current.today), Role.LABEL, Modifier.align(Alignment.CenterEnd), color = palette.ink2)
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(scroll), content = content)
    }
}

object DayLabel {
    /** "Today", "Yesterday" or "Thu 24 Dec". */
    fun short(key: String, today: String): String = when (key) {
        today -> "Today"
        DayKey.addDays(today, -1) -> "Yesterday"
        else -> dated(key)
    }

    fun dated(key: String): String = format(key, "EEEdMMM")

    fun weekday(key: String): String = format(key, "EEE")

    /** The phone's own order of day and month. */
    fun format(key: String, skeleton: String): String {
        val pattern = AndroidDateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton)
        return DayKey.date(key)?.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault())) ?: key
    }

    /** "07:10" or "7:10 AM", as the phone is set. */
    fun time(instant: Instant): String {
        val pattern = AndroidDateFormat.getBestDateTimePattern(Locale.getDefault(), if (is24Hour) "Hm" else "hm")
        return instant.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
    }

    /** Set when the app comes to the front; reading it needs a context. */
    var is24Hour: Boolean = true
}
