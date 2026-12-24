package com.hussainn7.equilibrium.ui.body

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.charts.ChartDays
import com.hussainn7.equilibrium.ui.charts.ChartReading
import com.hussainn7.equilibrium.ui.charts.ChartTitle
import com.hussainn7.equilibrium.ui.charts.Prose
import com.hussainn7.equilibrium.ui.charts.TrendChart
import com.hussainn7.equilibrium.ui.charts.TrendStyle
import com.hussainn7.equilibrium.ui.charts.rememberChartSelection
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.ThatFits
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.pressable
import com.hussainn7.equilibrium.ui.design.rememberCenters
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.trends.TrendPage
import androidx.compose.ui.semantics.Role as SemanticsRole

/** The slow values: now against a few months ago. The chosen one is drawn above the table. */
@Composable
fun OverMonths(story: BodyStory) {
    var chosen by rememberSaveable { mutableStateOf<BodyValue?>(null) }
    val value = chosen?.takeIf { story.rows.any { row -> row.value == it } } ?: story.lead.leading ?: story.rows.firstOrNull()?.value ?: return
    // Values drawn before have grown in already.
    val charts = rememberSaveableStateHolder()
    Part {
        key(value) { charts.SaveableStateProvider(value) { ValueChart(story, value) } }
        // All of them take their room, so the table stays put when another one is chosen.
        Box {
            for (row in story.rows) {
                Prose(row.value.meaning, if (row.value == value) Modifier else Modifier.alpha(0f).clearAndSetSemantics {})
            }
        }
        ThatFits(
            { Table(story, value, isStacked = false) { chosen = it } },
            { Table(story, value, isStacked = true) { chosen = it } },
        )
    }
}

@Composable
private fun ValueChart(story: BodyStory, value: BodyValue) {
    val today = LocalApp.current.today
    val selection = rememberChartSelection()
    val points = remember(story, value) { story.points.map { it.day to value.value(it) } }
    val axis = remember(points, today) { ChartDays(points.map { it.first }, today, story.span) }
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        ChartTitle(value.label, idle = if (story.span > 1) TrendPage.WEEKLY else "Last 30 days", widest = "12,345") {
            selection.day?.let { day ->
                ChartReading(axis.name(day), points.firstOrNull { it.first == day }?.second?.let(value::text) ?: "No data")
            }
        }
        TrendChart(
            points, value.label, selection, style = if (value.isAmount) TrendStyle.AMOUNTS else TrendStyle.LINE, span = story.span,
            finest = if (value == BodyValue.VO2_MAX) 0.5 else 1.0,
            format = remember(value) { value::axis }, exact = remember(value) { value::text },
        )
    }
}

// Table

@Composable
private fun Table(story: BodyStory, value: BodyValue, isStacked: Boolean, onChoose: (BodyValue) -> Unit) {
    val colors = palette
    val centers = rememberCenters(story.rows.size)
    val position by animateFloatAsState(story.rows.indexOfFirst { it.value == value }.toFloat(), tween(260), label = "value")
    val columns = rememberColumns(story)
    Column(
        Modifier.fillMaxWidth().drawBehind {
            val y = centers.at(position) ?: return@drawBehind
            drawRect(colors.ink, Offset(-margin.toPx(), y - 1.2.dp.toPx()), Size(9.dp.toPx(), 2.4.dp.toPx()))
        },
    ) {
        if (!isStacked) Titles(story.thenName, columns)
        story.rows.forEachIndexed { i, row ->
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
            val isOn = row.value == value
            val haptics = LocalHapticFeedback.current
            val choose = {
                if (!isOn) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onChoose(row.value)
            }
            Box(
                Modifier.fillMaxWidth().onPlaced { centers[i] = it.positionInParent().y + it.size.height / 2f }.pressable(choose)
                    .clearAndSetSemantics {
                        contentDescription = spoken(row, story.thenName)
                        role = SemanticsRole.Tab
                        selected = isOn
                        onClick("Show it over the months") {
                            choose()
                            true
                        }
                    }
                    .defaultMinSize(minHeight = 48.dp).padding(vertical = 12.dp),
                Alignment.CenterStart,
            ) { if (isStacked) StackedRow(row, story.thenName, isOn) else TableRow(row, story.thenName, columns, isOn) }
        }
    }
}

private data class Columns(val then: Dp, val now: Dp)

/** Just wide enough, because small phones need the room for the names. */
@Composable
private fun rememberColumns(story: BodyStory): Columns {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(story, measurer, density) {
        fun width(text: String, role: Role, weight: Int) = measurer.measure(text, role.style(weight), maxLines = 1).size.width
        fun column(title: String, values: List<String>, weight: Int) =
            with(density) { (values.map { width(it, Role.ROW, weight) } + width(title, Role.AXIS, 500)).max().toDp() }
        Columns(
            then = column(story.thenName.orEmpty(), story.rows.map(::thenText), 500),
            now = column("Now", story.rows.map { it.value.text(it.now) }, 600),
        )
    }
}

private fun thenText(row: BodyStory.Row): String = row.then?.let(row.value::text) ?: "–"

@Composable
private fun Titles(thenName: String?, columns: Columns) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clearAndSetSemantics {}, Arrangement.spacedBy(GAP)) {
        Text("Averages of 30 days", Role.AXIS, Modifier.weight(1f), color = palette.ink2)
        if (thenName != null) Text(thenName, Role.AXIS, Modifier.width(columns.then), color = palette.ink2, align = TextAlign.End, maxLines = 1)
        Text("Now", Role.AXIS, Modifier.width(columns.now), color = palette.ink2, align = TextAlign.End, maxLines = 1)
    }
}

@Composable
private fun TableRow(row: BodyStory.Row, thenName: String?, columns: Columns, isOn: Boolean) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(GAP)) {
        Name(row.value.label, isOn, Modifier.weight(1f).alignByBaseline())
        if (thenName != null) {
            Text(
                thenText(row), Role.ROW, Modifier.width(columns.then).alignByBaseline(), color = palette.ink2, align = TextAlign.End, maxLines = 1,
            )
        }
        Text(row.value.text(row.now), Role.ROW, Modifier.width(columns.now).alignByBaseline(), weight = 600, align = TextAlign.End, maxLines = 1)
    }
}

/** For large text. */
@Composable
private fun StackedRow(row: BodyStory.Row, thenName: String?, isOn: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Name(row.value.label, isOn)
        Text(row.value.text(row.now), Role.ROW, weight = 600)
        if (row.then != null && thenName != null) Text("${thenText(row)} in $thenName", Role.LABEL, color = palette.ink2)
    }
}

/** The bold name keeps its room, so the columns never move. */
@Composable
private fun Name(text: String, isOn: Boolean, modifier: Modifier = Modifier) {
    Box(modifier) {
        Text(text, Role.ROW, Modifier.alpha(0f), weight = 650)
        Text(text, Role.ROW, weight = if (isOn) 650 else 500)
    }
}

private fun spoken(row: BodyStory.Row, thenName: String?): String {
    val then = if (row.then != null && thenName != null) ", ${thenText(row)} in $thenName" else ""
    return "${row.value.label}, ${row.value.text(row.now)} now$then"
}

private val GAP = 20.dp
