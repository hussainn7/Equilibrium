package com.hussainn7.equilibrium.ui.today.night

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.engine.BriefEngine
import com.hussainn7.equilibrium.core.model.Night
import com.hussainn7.equilibrium.core.model.SleepSession
import com.hussainn7.equilibrium.core.model.SleepStage
import com.hussainn7.equilibrium.ui.charts.ChartReading
import com.hussainn7.equilibrium.ui.charts.NightHours
import com.hussainn7.equilibrium.ui.charts.growsIn
import com.hussainn7.equilibrium.ui.charts.rememberGrowth
import com.hussainn7.equilibrium.ui.charts.rememberLettering
import com.hussainn7.equilibrium.ui.charts.scrub
import com.hussainn7.equilibrium.ui.design.NightRuler
import com.hussainn7.equilibrium.ui.design.inDp
import com.hussainn7.equilibrium.ui.design.label
import com.hussainn7.equilibrium.ui.design.lineLength
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.shownStages
import com.hussainn7.equilibrium.ui.shell.DayLabel
import java.time.Instant

private const val SCALE = 1.85f
private const val BASELINE = 12 * SCALE

/** The part of the night under the finger, 0…1. Read it only while drawing or in the words it changes. */
@Stable
class NightCursor {
    var part: Float? by mutableStateOf(null)
}

/**
 * The night as a ruler, large: how deep on the left, the time below, and a hairline that
 * tells the stage under the finger.
 */
@Composable
fun NightChart(session: SleepSession, cursor: NightCursor, modifier: Modifier = Modifier) {
    val colors = palette
    val letters = rememberLettering()
    val growth = rememberGrowth()
    val night = remember(session) { Night.of(session) }
    val isStaged = night.hasStages
    val names = if (isStaged) shownStages.map { it to it.label } else listOf(SleepStage.LIGHT to "Asleep")
    val gutter = names.maxOf { (_, name) -> letters.width(name) } + 10
    val bottom = BASELINE + names.maxOf { (stage, _) -> stage.lineLength } * SCALE + 1

    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = nightWords(session) }) {
        Box(Modifier.fillMaxWidth().height(bottom.dp).clipToBounds()) {
            Canvas(Modifier.fillMaxSize()) {
                inDp { width, _ ->
                    for ((stage, name) in names) {
                        val isAwake = stage == SleepStage.AWAKE
                        val end = BASELINE + stage.lineLength * SCALE
                        if (!isAwake) drawRect(colors.line, Offset(gutter, end - 0.375f), Size(width - gutter, 0.75f))
                        // "Awake" hangs from the top, the others sit on their line.
                        val y = if (isAwake) letters.size * 0.6f else minOf(end, bottom - letters.size * 0.5f)
                        letters.draw(this, name, Offset(0f, y), colors.ink2, anchor = Offset(0f, 0.5f))
                    }
                }
            }
            val scrubber = if (!isStaged) Modifier else Modifier.scrub({ x, width -> session.spanAt(x / width) }) { x, width ->
                cursor.part = x?.let { (it / width).coerceIn(0f, 1f) }
            }
            NightRuler(
                night, Modifier.padding(start = gutter.dp).growsIn(growth).then(scrubber), SCALE,
                growth = { growth.value }, cursor = { cursor.part },
            )
        }
        NightHours(session.start, session.end, Modifier.padding(start = gutter.dp))
    }
}

private fun SleepSession.moment(part: Float): Instant =
    start.plusMillis(((end.toEpochMilli() - start.toEpochMilli()) * part.coerceIn(0f, 1f).toDouble()).toLong())

/** -1 where the band recorded nothing. */
private fun SleepSession.spanAt(part: Float): Int {
    val time = moment(part)
    return stages.indexOfFirst { it.start <= time && it.end > time }
}

/** Time and stage under the finger. */
internal fun nightReading(session: SleepSession, part: Float): ChartReading {
    val stage = session.stages.getOrNull(session.spanAt(part))?.stage
    return ChartReading(DayLabel.time(session.moment(part)), stage?.label ?: "Asleep")
}

internal fun nightWords(session: SleepSession): String {
    val minutes = session.stageMinutes
    val hours = "The night, from ${DayLabel.time(session.start)} to ${DayLabel.time(session.end)}."
    if ((minutes[SleepStage.DEEP] ?: 0.0) + (minutes[SleepStage.REM] ?: 0.0) <= 0) {
        return "$hours Your band recorded that you were asleep, not how deeply."
    }
    return hours + shownStages.reversed().joinToString(prefix = " ", postfix = ".") {
        "${it.label} ${BriefEngine.duration(minutes[it] ?: 0.0)}"
    }
}
