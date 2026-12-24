package com.hussainn7.equilibrium.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.engine.Baseline
import com.hussainn7.equilibrium.core.engine.Vital
import com.hussainn7.equilibrium.core.engine.Words
import com.hussainn7.equilibrium.ui.charts.ChartReading
import com.hussainn7.equilibrium.ui.charts.ChartTitle
import com.hussainn7.equilibrium.ui.charts.Compared
import com.hussainn7.equilibrium.ui.charts.DetailHead
import com.hussainn7.equilibrium.ui.charts.Prose
import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.charts.TrendChart
import com.hussainn7.equilibrium.ui.charts.rememberChartSelection
import com.hussainn7.equilibrium.ui.design.ChartKey
import com.hussainn7.equilibrium.ui.design.KeyMark
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.shell.DayLabel
import com.hussainn7.equilibrium.ui.shell.DetailScreen
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.today.night.MissingWords
import com.hussainn7.equilibrium.ui.today.night.VitalStory
import com.hussainn7.equilibrium.ui.today.night.meaning
import com.hussainn7.equilibrium.ui.today.night.number
import com.hussainn7.equilibrium.ui.today.night.rangeText
import com.hussainn7.equilibrium.ui.today.night.title
import com.hussainn7.equilibrium.ui.today.night.unitWord
import com.hussainn7.equilibrium.ui.today.night.verdict
import com.hussainn7.equilibrium.ui.today.night.vitalReason
import com.hussainn7.equilibrium.ui.today.night.whatMovesIt
import com.hussainn7.equilibrium.ui.today.night.words

@Composable
fun VitalScreen(vital: Vital, day: String) {
    val app = LocalApp.current
    val story = remember(app.summaries, vital, day) { VitalStory(vital, day, app::summary) }
    DetailScreen(vital.title, day) {
        Head(story)
        if (story.points.count { it.second != null } > 1) MonthPart(story, isToday = day == app.today)
        Part("What it is") {
            Prose(if (vital == Vital.HRV) "HRV is short for heart rate variability. ${vital.meaning}" else vital.meaning)
            Prose(vital.whatMovesIt)
        }
        Part("How this is worked out") {
            Prose(
                "Your usual is your average of the last 30 nights, wide enough to hold nearly all of them. " +
                    "It needs ${Words.number(Baseline.RELIABLE_COUNT)} nights to start with.",
            )
            Prose(app.settings.source.words)
        }
        MedicalNote()
    }
}

@Composable
private fun Head(story: VitalStory) {
    val vital = story.vital
    val reading = story.reading
    val value = story.value
    if (reading?.value == null) return DetailHead("Not measured", MissingWords.vital(vital, LocalApp.current.settings.source))
    if (value == null) {
        return DetailHead("Learning your usual", "Skin temperature only means something next to your usual, which takes a few nights.")
    }
    DetailHead(
        reading.verdict, vitalReason(reading),
        value = {
            Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(8.dp)) {
                val number = if (vital.isRelative) Say.signed(value, vital.fractionDigits) else vital.number(value)
                Text(number, Role.DISPLAY, Modifier.alignByBaseline())
                Text(vital.unitWord, Role.SECTION, Modifier.alignByBaseline(), weight = 500)
            }
        },
    ) {
        val normal = reading.normal
        val low = reading.low
        val high = reading.high
        when {
            low == null || high == null -> Text("learning your usual", Role.LABEL, color = palette.ink2)
            vital.isRelative -> {
                Text("from your usual", Role.LABEL, color = palette.ink2)
                Text("mostly ${vital.rangeText(low, high)}", Role.LABEL, color = palette.ink2)
            }
            else -> {
                if (normal != null) Compared("usual", vital.number(normal))
                Compared("mostly", vital.rangeText(low, high))
            }
        }
    }
}

@Composable
private fun MonthPart(story: VitalStory, isToday: Boolean) {
    val vital = story.vital
    val today = LocalApp.current.today
    val selection = rememberChartSelection()
    Part {
        ChartTitle(
            "Last 30 days",
            idle = if (story.usual == null) "" else if (vital.isRelative) "Against your usual" else vital.unitWord,
            widest = "+0.0 ${vital.unitWord}",
        ) {
            selection.day?.let { day ->
                val value = story.points.firstOrNull { it.first == day }?.second
                ChartReading(DayLabel.short(day, today), value?.let(story::labelWithUnit) ?: "Not measured")
            }
        }
        TrendChart(
            story.points, vital.label, selection, usual = story.usual, scale = story.scale,
            finest = if (vital.fractionDigits > 0) 0.5 else 1.0,
            format = remember(story) { story::label }, exact = remember(story) { story::labelWithUnit },
        )
        ChartKey(
            *listOfNotNull(
                KeyMark.LINE to vital.title,
                (KeyMark.BUBBLE to if (isToday) "Last night" else "This night").takeIf { story.points.last().second != null },
                (KeyMark.BAND to "Your usual").takeIf { story.usual != null },
            ).toTypedArray(),
        )
    }
}
