package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.engine.Words
import com.hussainn7.equilibrium.core.engine.Zone
import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.design.BalanceScale
import com.hussainn7.equilibrium.ui.design.DurationText
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.ThatFits
import com.hussainn7.equilibrium.ui.design.VialReading
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.isLargeText
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.pressable
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Route

/** Recovery, sleep and load, each with its comparison and a way to its own screen. */
@Composable
fun ThreeValues(page: DayPage, modifier: Modifier = Modifier) {
    val hidesScores = LocalApp.current.settings.hideScores
    val values = remember(page, hidesScores) { listOf(recovery(page, hidesScores), sleep(page), load(page, hidesScores)) }
    if (isLargeText) {
        Rows(values, page.day != null, modifier)
    } else {
        ThatFits({ Columns(values, page.day != null) }, { Rows(values, page.day != null) }, modifier = modifier)
    }
}

/** Columns that start at the same places on every day. The middle one is wider: a night's length needs the room. */
@Composable
private fun Columns(values: List<DayValue>, isEnabled: Boolean) {
    val navigator = LocalNavigator.current
    Row(Modifier.fillMaxWidth().padding(start = margin, end = margin - 8.dp, top = 22.dp, bottom = 14.dp)) {
        for ((i, value) in values.withIndex()) {
            Column(
                Modifier.weight(if (i == 1) 1.18f else 1f).pressable({ navigator.open(value.route) }, enabled = isEnabled)
                    .padding(top = 8.dp, bottom = 8.dp, end = 6.dp),
            ) {
                Text(value.title, Role.LABEL, color = palette.ink2, maxLines = 1)
                Amount(value)
                Text(value.comparison, Role.LABEL, color = palette.ink2, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Rows(values: List<DayValue>, isEnabled: Boolean, modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    Column(modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp)) {
        for (value in values) {
            Row(
                Modifier.fillMaxWidth().pressable({ navigator.open(value.route) }, enabled = isEnabled).defaultMinSize(minHeight = 60.dp)
                    .padding(horizontal = margin, vertical = 12.dp),
                Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(value.title, Role.ROW, Modifier.alignByBaseline(), weight = 600, maxLines = 1)
                        Spacer(Modifier.weight(1f))
                        Amount(value, Modifier.alignByBaseline())
                    }
                    Text(value.comparison, Role.LABEL, color = palette.ink2)
                }
                Icon(IconKind.RIGHT, color = palette.tick)
            }
        }
    }
}

@Composable
private fun Amount(value: DayValue, modifier: Modifier = Modifier) = when {
    value.minutes != null -> DurationText(value.minutes, Role.VALUE, modifier)
    value.text != null -> Text(value.text, Role.VALUE, modifier, maxLines = 1)
    else -> MissingValue(modifier)
}

/** An empty place on the instrument. The words under it say why. */
@Composable
private fun MissingValue(modifier: Modifier = Modifier) {
    val tick = palette.tick
    Box(modifier.clearAndSetSemantics {}, contentAlignment = Alignment.CenterStart) {
        Text("0", Role.VALUE, Modifier.alpha(0f))
        Canvas(Modifier.size(22.dp, 2.4.dp)) { drawRect(tick) }
    }
}

/** One of the three: a text, a length, or neither when nothing was measured. */
internal data class DayValue(val title: String, val comparison: String, val route: Route, val text: String? = null, val minutes: Double? = null)

internal fun recovery(page: DayPage, hidesScores: Boolean): DayValue {
    val route = Route.Recovery(page.key)
    val day = page.day
    val recovery = day?.recovery ?: return DayValue("Recovery", if (page.isWaiting) "not in yet" else "not recorded", route)
    // Without three nights to compare with, a score would be made up.
    if (recovery.components.none { it.normal != null }) return DayValue("Recovery", "learning", route)
    val word = when (recovery.zone) {
        Zone.HIGH -> "High"
        Zone.MEDIUM -> "Medium"
        Zone.LOW -> "Low"
    }
    return DayValue("Recovery", Words.recovery(day, page.usualRecovery), route, if (hidesScores) word else "${recovery.score}")
}

internal fun sleep(page: DayPage): DayValue {
    val route = Route.Sleep(page.key)
    val sleep = page.day?.sleep?.takeIf { it.hasData }
        ?: return DayValue("Sleep", if (page.isWaiting) "not in yet" else "not recorded", route)
    return DayValue("Sleep", Words.sleep(sleep.sleptMinutes, sleep.needMinutes), route, minutes = sleep.sleptMinutes)
}

internal fun load(page: DayPage, hidesScores: Boolean): DayValue {
    val route = Route.Balance(page.key)
    val load = page.reading.load
    if (page.day == null || load == null) return DayValue("Load", if (page.isToday) "nothing yet" else "not recorded", route)
    return DayValue("Load", page.day.loadWord(page.isToday, hidesScores), route, if (hidesScores) page.reading.loadWord else Say.whole(load))
}

/** The words under the vial, for people who switched scores off. */
internal val VialReading.loadWord: String
    get() {
        val position = BalanceScale(typical).position(load ?: 0.0)
        return if (position < 0.35) "Light" else if (position < 0.65) "Typical" else "Hard"
    }
