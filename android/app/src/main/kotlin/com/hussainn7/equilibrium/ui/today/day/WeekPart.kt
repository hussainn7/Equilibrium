package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.design.ChartKey
import com.hussainn7.equilibrium.ui.design.KeyMark
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.StaticVial
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.VialSize
import com.hussainn7.equilibrium.ui.design.isLargeText
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.pressable
import com.hussainn7.equilibrium.ui.shell.DayLabel

/** "This week": seven days under each other on the same scale. Tapping one goes to it. */
@Composable
fun WeekPart(page: DayPage, showsNumbers: Boolean, onSelect: (String) -> Unit) {
    val summary = remember(page) { page.week.mapNotNull { it.day }.rangeSummary(today = if (page.isToday) page.key else "") }
    Part(if (page.isToday) "This week" else "That week", trailing = summary) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column { for (day in page.week) WeekRow(day, page, showsNumbers, onSelect) }
            ChartKey(KeyMark.BUBBLE to "Load", KeyMark.RANGE to "Range that day", KeyMark.TYPICAL to "Typical day")
        }
    }
}

@Composable
private fun WeekRow(item: DayPage.WeekDay, page: DayPage, showsNumbers: Boolean, onSelect: (String) -> Unit) {
    val isShown = item.key == page.key
    val word = item.day?.rangeWord(isToday = page.isToday && isShown) ?: "No data"
    val isEnabled = item.day != null && !isShown
    val row = Modifier.fillMaxWidth()
        .then(if (isEnabled) Modifier.pressable({ onSelect(item.key) }, "Open this day") else Modifier)
        .clearAndSetSemantics {
            contentDescription = "${spokenDay(item.key, if (page.isToday) page.key else "")}. ${spoken(item, word, showsNumbers)}"
            selected = isShown
        }
    val density = LocalDensity.current
    if (isLargeText) {
        Column(row.padding(vertical = 8.dp), Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Name(item.key, isShown)
                Word(word, isShown)
            }
            StaticVial(item.reading, VialSize.ROW)
        }
    } else {
        Row(row.height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Name(item.key, isShown, Modifier.width(with(density) { 44.sp.toDp() }))
            Box(Modifier.weight(1f).fillMaxHeight().typicalLine(), contentAlignment = Alignment.Center) { StaticVial(item.reading, VialSize.ROW) }
            Word(word, isShown, Modifier.defaultMinSize(minWidth = with(density) { 66.sp.toDp() }).padding(start = 8.dp))
        }
    }
}

@Composable
private fun Name(key: String, isShown: Boolean, modifier: Modifier = Modifier) =
    Text(DayLabel.weekday(key), Role.LABEL, modifier, weight = if (isShown) 650 else 500, maxLines = 1)

@Composable
private fun Word(word: String, isShown: Boolean, modifier: Modifier = Modifier) =
    Text(word, Role.LABEL, modifier, color = palette.ink2, weight = if (isShown) 650 else 500, align = TextAlign.End, maxLines = 1)

private fun spoken(item: DayPage.WeekDay, word: String, showsNumbers: Boolean): String {
    val day = item.day
    if (day == null || !showsNumbers) return word
    val load = "$word, load ${Say.whole(day.load.score)}"
    if (day.balance.state == BalanceState.UNKNOWN) return load
    return "$load, range ${Say.whole(day.balance.targetLow)} to ${Say.whole(day.balance.targetHigh)}"
}

/** A piece of the dotted line for a typical day. Twelve dashes to a row of 48 dp, so all rows join into one line. */
@Composable
private fun Modifier.typicalLine(): Modifier {
    val ink = palette.ink
    return drawBehind {
        val dashes = PathEffect.dashPathEffect(floatArrayOf(1.5.dp.toPx(), 2.5.dp.toPx()))
        drawLine(ink, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 1.2.dp.toPx(), pathEffect = dashes)
    }
}
