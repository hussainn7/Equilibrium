package com.hussainn7.equilibrium.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.engine.RecoveryResult
import com.hussainn7.equilibrium.core.engine.Zone
import com.hussainn7.equilibrium.ui.charts.ChartReading
import com.hussainn7.equilibrium.ui.charts.ChartScale
import com.hussainn7.equilibrium.ui.charts.ChartTitle
import com.hussainn7.equilibrium.ui.charts.Compared
import com.hussainn7.equilibrium.ui.charts.DetailHead
import com.hussainn7.equilibrium.ui.charts.Prose
import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.charts.TrendChart
import com.hussainn7.equilibrium.ui.charts.rememberChartSelection
import com.hussainn7.equilibrium.ui.design.ChartKey
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.KeyMark
import com.hussainn7.equilibrium.ui.design.LineRow
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.SmallGauge
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.ThatFits
import com.hussainn7.equilibrium.ui.design.isLargeText
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.pressable
import com.hussainn7.equilibrium.ui.shell.DayLabel
import com.hussainn7.equilibrium.ui.shell.DetailScreen
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Route
import com.hussainn7.equilibrium.ui.shell.Sheet
import com.hussainn7.equilibrium.ui.today.night.MissingWords
import com.hussainn7.equilibrium.ui.today.night.RecoveryStory
import com.hussainn7.equilibrium.ui.today.night.word
import com.hussainn7.equilibrium.ui.today.night.words

private val gaugeWidth = 124.dp

@Composable
fun RecoveryScreen(day: String) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val isToday = day == app.today
    val story = remember(app.summaries, day, isToday) { RecoveryStory(day, app.summary(day), app.history(day, 30), isToday) }
    DetailScreen("Recovery", day) {
        Head(story, app.settings.hideScores)
        if (story.movers.isNotEmpty()) MoversPart(story, day)
        if (story.points.count { it.second != null } > 1) MonthPart(story, isToday, app.settings.hideScores)
        Part("How this is worked out") {
            Prose(
                "Each value is compared with your own last 30 nights. HRV counts most, then resting heart rate and sleep, " +
                    "then breathing. If one is missing, the others count for more.",
            )
            Prose("Very low blood oxygen or a skin temperature far above your usual takes a few points off.")
            Prose(app.settings.source.words)
        }
        LineRow("Ask about your recovery", { navigator.sheet = Sheet.Ask(day, Sheet.Topic.RECOVERY) }) {
            Icon(IconKind.ASK, color = palette.ink2)
        }
    }
}

@Composable
private fun Head(story: RecoveryStory, hidesScores: Boolean) {
    // Before the third night there is nothing to compare with, so any number would be made up.
    val result: RecoveryResult = story.result?.takeIf { it.nightsOfData >= 3 && !hidesScores }
        ?: return DetailHead(story.verdict, story.reason)
    DetailHead(story.verdict, story.reason, value = { Text("${result.score}", Role.DISPLAY) }) {
        when {
            result.isCalibrating -> Text("first estimate", Role.LABEL, color = palette.ink2)
            story.usual != null -> Compared("usual", Say.whole(story.usual.average))
        }
        Text("out of 100", Role.LABEL, color = palette.ink2)
    }
}

@Composable
private fun MoversPart(story: RecoveryStory, day: String) {
    val navigator = LocalNavigator.current
    Part("What moved it") {
        Column {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.spacedBy(12.dp)) {
                Text("Biggest effect first", Role.LABEL, Modifier.weight(1f), color = palette.ink2)
                if (!isLargeText) {
                    Row(Modifier.width(gaugeWidth).clearAndSetSemantics {}, Arrangement.SpaceBetween) {
                        Text("Lowers", Role.LABEL, color = palette.ink2)
                        Text("Lifts", Role.LABEL, color = palette.ink2)
                    }
                }
            }
            for (mover in story.movers) {
                Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
                MoverRow(mover) { navigator.open(mover.vital?.let { Route.VitalDetail(it, day) } ?: Route.Sleep(day)) }
            }
        }
        if (story.result?.usesHRV == false) Prose(MissingWords.RECOVERY_WITHOUT_HRV)
    }
}

@Composable
private fun MoverRow(mover: RecoveryStory.Mover, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(onClick).semantics { stateDescription = mover.effect }
            .defaultMinSize(minHeight = 60.dp).padding(vertical = 8.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
            Text(mover.name, Role.ROW)
            ValueAndUsual(mover.value, mover.comparison)
        }
        if (!isLargeText) SmallGauge(mover.place, Modifier.width(gaugeWidth), isOpen = mover.place == null)
    }
}

/** "70 ms · usual 62", or below each other when the text is large. */
@Composable
internal fun ValueAndUsual(value: String, usual: String) {
    ThatFits(
        {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(value, Role.LABEL, weight = 600)
                Text("· $usual", Role.LABEL, color = palette.ink2)
            }
        },
        {
            Column {
                Text(value, Role.LABEL, weight = 600)
                Text(usual, Role.LABEL, color = palette.ink2)
            }
        },
    )
}

@Composable
private fun MonthPart(story: RecoveryStory, isToday: Boolean, hidesScores: Boolean) {
    val today = LocalApp.current.today
    val selection = rememberChartSelection()
    val usual = story.usual?.range
    val format = remember(hidesScores) { if (hidesScores) { value: Double -> Zone.of(value).word } else Say::whole }
    Part {
        ChartTitle(
            "Last 30 days",
            idle = if (usual == null || hidesScores) "" else "Usual ${Say.whole(usual.start)}–${Say.whole(usual.endInclusive)}",
        ) {
            selection.day?.let { day ->
                val value = story.points.firstOrNull { it.first == day }?.second
                ChartReading(DayLabel.short(day, today), value?.let(format) ?: "No night")
            }
        }
        TrendChart(
            story.points, "Recovery", selection, usual = usual, format = format,
            // Words only make sense against the whole scale.
            scale = if (hidesScores) wholeScale else null,
        )
        ChartKey(
            *listOfNotNull(
                KeyMark.LINE to "Recovery",
                (KeyMark.BUBBLE to if (isToday) "Today" else "This day").takeIf { story.points.last().second != null },
                (KeyMark.BAND to "Your usual").takeIf { usual != null },
            ).toTypedArray(),
        )
    }
}

private val wholeScale = ChartScale.covering(0.0..100.0, step = 50.0)
