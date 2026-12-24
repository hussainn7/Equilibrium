package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.engine.BriefEngine
import com.hussainn7.equilibrium.core.engine.SleepResult
import com.hussainn7.equilibrium.core.model.Night
import com.hussainn7.equilibrium.core.model.SleepSession
import com.hussainn7.equilibrium.core.model.SleepStage
import com.hussainn7.equilibrium.ui.charts.NightHours
import com.hussainn7.equilibrium.ui.charts.growsIn
import com.hussainn7.equilibrium.ui.charts.rememberGrowth
import com.hussainn7.equilibrium.ui.charts.shortDuration
import com.hussainn7.equilibrium.ui.design.NightRuler
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.StageSwatch
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.ThatFits
import com.hussainn7.equilibrium.ui.design.isLargeText
import com.hussainn7.equilibrium.ui.design.label
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.pressable
import com.hussainn7.equilibrium.ui.design.shownStages
import com.hussainn7.equilibrium.ui.shell.DayLabel
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Route

/** "Last night": the ruler, its times and the four stages. Opens the sleep screen. */
@Composable
fun NightPart(page: DayPage) {
    val navigator = LocalNavigator.current
    val title = if (page.isToday) "Last night" else "The night before"
    val session = page.day?.record?.mainSleep
    val sleep = page.day?.sleep?.takeIf { it.hasData }
    if (session == null || sleep == null) {
        Part(title, trailing = if (page.isWaiting) "Not in yet" else "Not recorded") {
            Text(
                if (page.isWaiting) "It shows up here after your band has synced." else "Your band didn’t record this night.",
                Role.ROW, color = palette.ink2,
            )
        }
        return
    }
    val spoken = remember(session, sleep) { spoken(session, sleep) }
    Part(
        title,
        Modifier.pressable({ navigator.open(Route.Sleep(page.key)) }, "Open Sleep").clearAndSetSemantics { contentDescription = "$title. $spoken" },
        trailing = "${sleep.sleptMinutes.shortDuration} asleep",
    ) {
        val night = remember(session) { Night.of(session) }
        val growth = rememberGrowth()
        Column {
            NightRuler(night, Modifier.growsIn(growth), growth = { growth.value })
            NightHours(session.start, session.end)
            Spacer(Modifier.height(14.dp))
            if (night.hasStages) {
                StageLengths(remember(session) { session.stageMinutes })
            } else {
                Text("Only the time asleep was recorded, no stages.", Role.LABEL, color = palette.ink2)
            }
        }
    }
}

private fun spoken(session: SleepSession, sleep: SleepResult): String {
    val stages = session.stageMinutes
    val lengths = shownStages.asReversed().mapNotNull { stage ->
        stages[stage]?.takeIf { it >= 1 }?.let { "${stage.label} ${BriefEngine.duration(it)}." }
    }
    val times = "from ${DayLabel.time(session.start)} to ${DayLabel.time(session.end)}"
    return (listOf("${BriefEngine.duration(sleep.sleptMinutes)} asleep, $times.") + lengths).joinToString(" ")
}

/** Awake, REM, light and deep with their lengths: the key and the numbers in one. */
@Composable
private fun StageLengths(minutes: Map<SleepStage, Double>) {
    if (isLargeText) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (stage in shownStages) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    StageSwatch(stage)
                    Text(stage.label, Role.LABEL, Modifier.weight(1f), color = palette.ink2)
                    Length(minutes[stage])
                }
            }
        }
    } else {
        ThatFits(
            {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { for (stage in shownStages) StageCell(stage, minutes[stage]) }
            },
            {
                Row(horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                    for (column in listOf(0, 1)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            for (stage in listOf(shownStages[column], shownStages[column + 2])) StageCell(stage, minutes[stage])
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun StageCell(stage: SleepStage, minutes: Double?) {
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        StageSwatch(stage)
        Column {
            Text(stage.label, Role.AXIS, color = palette.ink2, maxLines = 1)
            Length(minutes)
        }
    }
}

@Composable
private fun Length(minutes: Double?) = Text((minutes ?: 0.0).shortDuration, Role.LABEL, weight = 600, maxLines = 1)
