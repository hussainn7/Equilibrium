package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.LargestText
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.ThatFits
import com.hussainn7.equilibrium.ui.design.bubblePath
import com.hussainn7.equilibrium.ui.design.inDp
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.shell.EnamelSheet
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.SheetHeader
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import com.hussainn7.equilibrium.ui.design.Role as Type

/**
 * Every day with data, a month at a time. A bubble above, inside or below the band tells how
 * the day went.
 */
@Composable
fun DayPicker(selected: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val app = LocalApp.current
    val locale = LocalLocale.current.platformLocale
    val firstWeekday = WeekFields.of(locale).firstDayOfWeek
    // Newest first in a list that starts at the bottom, so it opens with the chosen month
    // there and the ones before it above.
    val months = remember(app.summaries, app.today, locale) { PickerMonth.all(app.summaries, app.today, firstWeekday).asReversed() }
    val list = rememberLazyListState(months.indexOfFirst { it.id == selected.take(7) }.coerceAtLeast(0))
    EnamelSheet(onDismiss) { close ->
        Column(Modifier.fillMaxHeight(0.86f)) {
            SheetHeader("Pick a day", close)
            LargestText(1.3f) {
                Row(Modifier.padding(horizontal = margin - 6.dp).padding(bottom = 8.dp).clearAndSetSemantics {}) {
                    for (i in 0L..6L) {
                        val name = firstWeekday.plus(i).getDisplayName(TextStyle.SHORT_STANDALONE, locale)
                        Text(name, Type.AXIS, Modifier.weight(1f), color = palette.ink2, align = TextAlign.Center, maxLines = 1)
                    }
                }
            }
            EngravedRule()
            LazyColumn(Modifier.weight(1f), list, reverseLayout = true, verticalArrangement = Arrangement.Top) {
                items(months, key = { it.id }) { month ->
                    Month(month, selected, app.today) {
                        onSelect(it)
                        close()
                    }
                }
            }
            Key()
        }
    }
}

@Composable
private fun Key() {
    Column(Modifier.clearAndSetSemantics {}) {
        EngravedRule()
        FlowRow(
            Modifier.navigationBarsPadding().padding(horizontal = margin, vertical = 12.dp), Arrangement.spacedBy(20.dp),
            Arrangement.spacedBy(6.dp),
        ) {
            for ((level, label) in listOf(1.7 to "Over", 0.0 to "In range", -1.7 to "Under")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Staff(listOf(level), listOf(true), Modifier.width(26.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(label, Type.AXIS, color = palette.ink2)
                }
            }
        }
    }
}

@Composable
private fun Month(month: PickerMonth, selected: String, today: String, onSelect: (String) -> Unit) {
    val title: @Composable (Modifier) -> Unit = { Text(month.title, Type.SECTION, it.semantics { heading() }) }
    val summary: @Composable (Modifier) -> Unit = { Text(month.summary, Type.LABEL, it, color = palette.ink2) }
    Column(Modifier.padding(horizontal = margin - 6.dp).padding(bottom = 6.dp), Arrangement.spacedBy(4.dp)) {
        ThatFits(
            {
                Row(Modifier.fillMaxWidth()) {
                    title(Modifier.alignByBaseline())
                    Spacer(Modifier.width(12.dp).weight(1f))
                    summary(Modifier.alignByBaseline())
                }
            },
            {
                Column {
                    title(Modifier)
                    summary(Modifier)
                }
            },
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 20.dp),
        )
        LargestText(1.6f) { for (week in month.weeks) Week(week, selected, today, onSelect) }
    }
}

@Composable
private fun Week(days: List<PickerMonth.Day?>, selected: String, today: String, onSelect: (String) -> Unit) {
    Box(Modifier.height(if (LocalDensity.current.fontScale > 1.3f) 80.dp else 69.dp), contentAlignment = Alignment.BottomCenter) {
        Staff(days.map { it?.level }, days.map { it != null }, Modifier.fillMaxWidth().padding(bottom = 4.dp))
        Row(Modifier.fillMaxHeight()) {
            for (day in days) {
                if (day == null) Spacer(Modifier.weight(1f)) else Number(day, day.key == selected, day.key == today, Modifier.weight(1f)) { onSelect(day.key) }
            }
        }
    }
}

@Composable
private fun Number(day: PickerMonth.Day, isOn: Boolean, isToday: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val color = when {
        isOn -> palette.enamel
        isToday -> palette.steel
        else -> palette.ink
    }
    Box(
        modifier.fillMaxHeight().selectable(isOn, remember { MutableInteractionSource() }, null, enabled = day.isAvailable, onClick = onClick)
            .clearAndSetSemantics { contentDescription = "${spokenDay(day.key, if (isToday) day.key else "")}. ${day.word}" },
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            Modifier.padding(top = 3.dp).then(if (isOn) Modifier.background(palette.ink, RoundedCornerShape(7.dp)) else Modifier)
                .defaultMinSize(minWidth = 30.dp, minHeight = 24.dp).padding(horizontal = 4.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "${day.number}", Type.LABEL, Modifier.alpha(if (day.isAvailable) 1f else 0.4f), color,
                weight = if (isOn || isToday) 650 else 500, maxLines = 1,
            )
        }
    }
}

/**
 * Days as bubbles on a band, like notes on a staff: above is over that day's range, below is
 * under it.
 *
 * @param places which cells belong to the month; the band covers only those.
 */
@Composable
private fun Staff(levels: List<Double?>, places: List<Boolean>, modifier: Modifier = Modifier) {
    val colors = palette
    Canvas(modifier.height(38.dp)) {
        inDp { width, height ->
            val cell = width / levels.size
            val middle = height / 2
            val half = 5.5f
            val inset = if (levels.size > 1) 6f else 0f
            val left = places.indexOf(true) * cell + inset
            val band = Size((places.lastIndexOf(true) + 1) * cell - inset - left, 2 * half)
            drawRect(colors.band, Offset(left, middle - half), band)
            for (y in listOf(middle - half, middle + half)) drawRect(colors.ink, Offset(left, y - 0.5f), Size(band.width, 1f))
            levels.forEachIndexed { i, level ->
                if (level == null) return@forEachIndexed
                val bubble = bubblePath(Offset((i + 0.5f) * cell, middle - bubbleOffset(level, half)), Size(11f, 8f))
                drawPath(bubble, colors.air)
                drawPath(bubble, colors.rim, style = Stroke(1.3f))
            }
        }
    }
}
