package com.hussainn7.equilibrium.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.engine.Words
import com.hussainn7.equilibrium.core.model.SleepSession
import com.hussainn7.equilibrium.ui.charts.BedWakeChart
import com.hussainn7.equilibrium.ui.charts.ChartSelection
import com.hussainn7.equilibrium.ui.charts.ChartTitle
import com.hussainn7.equilibrium.ui.charts.ClockHours
import com.hussainn7.equilibrium.ui.charts.Compared
import com.hussainn7.equilibrium.ui.charts.DetailHead
import com.hussainn7.equilibrium.ui.charts.Prose
import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.charts.rememberChartSelection
import com.hussainn7.equilibrium.ui.charts.shortDuration
import com.hussainn7.equilibrium.ui.design.ChartKey
import com.hussainn7.equilibrium.ui.design.DurationText
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.KeyMark
import com.hussainn7.equilibrium.ui.design.LineRow
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.ThatFits
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.shell.DayLabel
import com.hussainn7.equilibrium.ui.shell.DetailScreen
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Sheet
import com.hussainn7.equilibrium.ui.today.night.NightChart
import com.hussainn7.equilibrium.ui.today.night.NightCursor
import com.hussainn7.equilibrium.ui.today.night.SleepStory
import com.hussainn7.equilibrium.ui.today.night.StageTable
import com.hussainn7.equilibrium.ui.today.night.nightReading
import com.hussainn7.equilibrium.ui.today.night.words
import kotlin.math.max

@Composable
fun SleepScreen(day: String) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val isToday = day == app.today
    val story = remember(app.summaries, day, isToday) { SleepStory(day, app.summary(day), app.history(day, 30), isToday) }
    DetailScreen("Sleep", day) {
        Head(story)
        if (story.session != null) NightPart(story.session, story)
        if (story.naps.isNotEmpty()) NapsPart(story.naps)
        if (story.nights.any { it.second != null }) HoursPart(story)
        if (story.slept != null) OwedPart(story, isToday)
        NeedPart(story, isToday)
        LineRow(if (isToday) "Ask about last night" else "Ask about this night", { navigator.sheet = Sheet.Ask(day, Sheet.Topic.SLEEP) }) {
            Icon(IconKind.ASK, color = palette.ink2)
        }
    }
}

@Composable
private fun Head(story: SleepStory) {
    if (story.slept == null) return DetailHead(story.verdict, story.reason)
    DetailHead(story.verdict, story.reason, value = { DurationText(story.slept, Role.DISPLAY) }) {
        if (story.need != null) Compared("needed", story.need.shortDuration)
        if (story.usualSleep != null) Compared("usual", story.usualSleep.average.shortDuration)
    }
}

@Composable
private fun NightPart(session: SleepSession, story: SleepStory) {
    val cursor = remember { NightCursor() }
    Part {
        ChartTitle("Through the night", idle = "${session.minutesInBed.shortDuration} in bed", widest = "Awake") {
            cursor.part?.let { nightReading(session, it) }
        }
        NightChart(session, cursor)
        if (story.stages.isEmpty()) {
            Prose("Your band only recorded that you were asleep, not how deeply.")
        } else {
            StageTable(story.stages)
        }
    }
}

@Composable
private fun NapsPart(naps: List<SleepSession>) {
    Part(if (naps.size == 1) "A nap" else "${Words.number(naps.size).replaceFirstChar(Char::uppercaseChar)} naps") {
        for (nap in naps) {
            val hours = "${DayLabel.time(nap.start)} to ${DayLabel.time(nap.end)}"
            ThatFits(
                {
                    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.SpaceBetween) {
                        Text(hours, Role.ROW, Modifier.alignByBaseline().padding(end = 8.dp), color = palette.ink2)
                        DurationText(nap.minutesAsleep, Role.ROW, Modifier.alignByBaseline(), weight = 600)
                    }
                },
                {
                    Column(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(2.dp)) {
                        Text(hours, Role.ROW, color = palette.ink2)
                        DurationText(nap.minutesAsleep, Role.ROW, weight = 600)
                    }
                },
            )
        }
        Prose("Naps count towards the sleep you needed.")
    }
}

@Composable
private fun HoursPart(story: SleepStory) {
    val selection = rememberChartSelection()
    Part {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                story.hours?.let { "Bed at ${ClockHours.time(it.bed)}, up at ${ClockHours.time(it.wake)}" } ?: "Bed and wake times",
                Role.SECTION, Modifier.semantics { heading() },
            )
            // The night under the finger takes the place of the sentence, so nothing moves.
            Box {
                val note = story.hoursNote
                    ?: if (story.usualHours == null) "Your usual hours show up after a week of nights." else "The 14 nights up to this one."
                Prose(note, Modifier.graphicsLayer { alpha = if (selection.day == null) 1f else 0f })
                NightUnderFinger(story, selection)
            }
        }
        BedWakeChart(story.nights, story.usualHours, selection)
        ChartKey(
            *listOfNotNull(
                KeyMark.BED_TO_WAKE to "Bed to wake", (KeyMark.BAND to "Your usual hours").takeIf { story.usualHours != null },
            ).toTypedArray(),
        )
    }
}

@Composable
private fun NightUnderFinger(story: SleepStory, selection: ChartSelection) {
    val day = selection.day ?: return
    val hours = story.nights.firstOrNull { it.first == day }?.second
    Text(
        buildAnnotatedString {
            append(DayLabel.short(day, LocalApp.current.today) + "  ")
            withStyle(SpanStyle(palette.ink, fontWeight = FontWeight(600))) {
                append(hours?.let { "${ClockHours.time(it.bed)} to ${ClockHours.time(it.wake)}" } ?: "Not recorded")
            }
        },
        Role.ROW, color = palette.ink2, weight = 400,
    )
}

@Composable
private fun OwedPart(story: SleepStory, isToday: Boolean) {
    val isEven = story.owed < 20
    Part("Sleep you still owe", trailing = if (isEven) "None" else Say.about(story.owed)) {
        Prose(
            if (isEven) {
                "Your last nights gave you what you needed."
            } else {
                "Left over from short nights. It fades by itself, so there’s no need to catch up in one go."
            },
        )
        if (isToday && story.nextNeed != null) Text("Aim for ${Say.about(story.nextNeed)} tonight.", Role.ROW, weight = 600)
    }
}

@Composable
private fun NeedPart(story: SleepStory, isToday: Boolean) {
    val settings = LocalApp.current.settings
    val base = settings.sleepNeedMinutes
    Part("How your need is worked out") {
        if (story.need != null) {
            val added = max(0.0, story.need - base)
            Column {
                Sum("Your base", Say.duration(base))
                Sum("A part of the sleep you owed", if (added < 1) "nothing" else "+ ${Say.duration(added)}")
                Spacer(Modifier.padding(vertical = 6.dp).fillMaxWidth().height(1.dp).background(palette.line))
                Sum(if (isToday) "Needed last night" else "Needed that night", Say.duration(story.need), isTotal = true)
            }
        }
        Prose(
            "Your base is the sleep you need on an ordinary night. You can change it in Settings. " +
                "A fifth of any sleep you owe is added, at most one hour.",
        )
        Prose(settings.source.words)
    }
}

@Composable
private fun Sum(name: String, value: String, isTotal: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp),
    ) {
        Text(
            name, Role.ROW, Modifier.weight(1f).alignByBaseline(), color = if (isTotal) palette.ink else palette.ink2,
            weight = if (isTotal) 600 else 500,
        )
        Text(value, Role.ROW, Modifier.alignByBaseline(), weight = 600, align = TextAlign.End)
    }
}
