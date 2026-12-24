package com.hussainn7.equilibrium.ui.today.night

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.charts.shortDuration
import com.hussainn7.equilibrium.ui.design.DurationText
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.SmallGauge
import com.hussainn7.equilibrium.ui.design.StageSwatch
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.ThatFits
import com.hussainn7.equilibrium.ui.design.duration
import com.hussainn7.equilibrium.ui.design.gaugePosition
import com.hussainn7.equilibrium.ui.design.label
import com.hussainn7.equilibrium.ui.design.palette

/** Each stage with its length, where that sits against your usual, and your usual. */
@Composable
fun StageTable(stages: List<SleepStory.Stage>, modifier: Modifier = Modifier) {
    val columns = rememberColumns(stages)
    ThatFits(
        { Table(stages, columns, hasGauge = true) },
        { Table(stages, columns, hasGauge = false) },
        { Stacked(stages) },
        modifier = modifier,
    )
}

/** Widths that every row shares. */
private data class Columns(val name: Dp, val length: Dp, val usual: Dp)

@Composable
private fun rememberColumns(stages: List<SleepStory.Stage>): Columns {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(stages, measurer, density) {
        fun widest(role: Role, weight: Int, words: List<AnnotatedString>): Dp =
            with(density) { words.maxOf { measurer.measure(it, role.style(weight), maxLines = 1).size.width }.toDp() }
        Columns(
            name = widest(Role.ROW, 500, stages.map { AnnotatedString(it.stage.label) }),
            length = widest(Role.ROW, 600, stages.map { duration(it.minutes, 0.56) }),
            usual = widest(Role.LABEL, 500, stages.map { AnnotatedString(it.usualWords) }),
        )
    }
}

@Composable
private fun Table(stages: List<SleepStory.Stage>, columns: Columns, hasGauge: Boolean) {
    Column {
        for (stage in stages) {
            if (stage != stages.first()) Rule()
            Row(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = 46.dp).semantics(mergeDescendants = true) {},
                Arrangement.spacedBy(11.dp), Alignment.CenterVertically,
            ) {
                StageSwatch(stage.stage)
                Text(stage.stage.label, Role.ROW, Modifier.width(columns.name), maxLines = 1)
                Box(Modifier.width(columns.length)) { DurationText(stage.minutes, Role.ROW, weight = 600) }
                if (hasGauge) Gauge(stage, Modifier.weight(1f).widthIn(min = 60.dp)) else Spacer(Modifier.weight(1f))
                Box(Modifier.width(columns.usual), Alignment.CenterEnd) { UsualLength(stage) }
            }
        }
    }
}

/** For large text. */
@Composable
private fun Stacked(stages: List<SleepStory.Stage>) {
    Column {
        for (stage in stages) {
            if (stage != stages.first()) Rule()
            Column(
                Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(4.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    StageSwatch(stage.stage)
                    Text(stage.stage.label, Role.ROW)
                }
                DurationText(stage.minutes, Role.ROW, weight = 600)
                UsualLength(stage)
            }
        }
    }
}

@Composable
private fun Rule() = Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.line))

/** Empty until the range is known. */
@Composable
private fun Gauge(stage: SleepStory.Stage, modifier: Modifier) {
    val range = stage.range
    if (range == null) {
        Spacer(modifier)
    } else {
        SmallGauge(
            gaugePosition(stage.minutes, range.start, range.endInclusive), modifier,
            usual = stage.usual?.let { gaugePosition(it.average, range.start, range.endInclusive) },
        )
    }
}

private val SleepStory.Stage.usualWords: String get() = usual?.let { "usual ${it.average.shortDuration}" } ?: "learning"

@Composable
private fun UsualLength(stage: SleepStory.Stage) = Text(stage.usualWords, Role.LABEL, color = palette.ink2, maxLines = 1)
