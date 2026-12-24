package com.hussainn7.equilibrium.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.model.Night
import com.hussainn7.equilibrium.core.model.SleepStage
import kotlin.math.max
import kotlin.math.round

/** The order used in every key and table. */
val shownStages = listOf(SleepStage.AWAKE, SleepStage.REM, SleepStage.LIGHT, SleepStage.DEEP)

val SleepStage.label: String
    get() = when (this) {
        SleepStage.AWAKE -> "Awake"
        SleepStage.REM -> "REM"
        SleepStage.LIGHT, SleepStage.UNKNOWN -> "Light"
        SleepStage.DEEP -> "Deep"
    }

/** The deeper the sleep, the longer the line. */
val SleepStage.lineLength: Float
    get() = when (this) {
        SleepStage.AWAKE -> 10f
        SleepStage.REM -> 18f
        SleepStage.LIGHT, SleepStage.UNKNOWN -> 34f
        SleepStage.DEEP -> 54f
    }

/** Repeats what the length already says. */
fun Palette.stage(stage: SleepStage): Color = when (stage) {
    SleepStage.AWAKE -> ink
    SleepStage.REM -> spiritEdge
    SleepStage.LIGHT, SleepStage.UNKNOWN -> steel2
    SleepStage.DEEP -> steel
}

/**
 * The night as a ruler: one line per step hangs from a baseline, awake stands above it.
 * Say what it shows in a content description on the group around it.
 *
 * @param scale 1 on Today, 1.85 on the sleep screen.
 * @param growth 0…1, lines grow from the baseline. Read only while drawing.
 * @param cursor the part under the finger while scrubbing, 0…1.
 */
@Composable
fun NightRuler(
    night: Night,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    growth: () -> Float = { 1f },
    cursor: () -> Float? = { null },
) {
    val colors = palette
    Canvas(modifier.fillMaxWidth().height((68 * scale).dp)) {
        inDp { width, height ->
            nightRuler(night, colors, width, scale, growth = growth())
            cursor()?.let { drawRect(colors.steel, Offset(it * width - 0.5f, 0f), Size(1f, height)) }
        }
    }
}

/** @param pitch smallest distance between two lines. */
fun DrawScope.nightRuler(
    night: Night, palette: Palette, width: Float, scale: Float, pitch: Float = 2.85f, lineWidth: Float = 1.7f, growth: Float = 1f,
) {
    val baseline = 12 * scale
    // Steps people can count: 4 minutes when there is room for them.
    val step = listOf(4, 5, 6, 8, 10, 12, 15).firstOrNull { width / (night.minutes / it) >= pitch } ?: 20
    val parts = night.parts(max(1, (night.minutes / step).toInt()))
    val gap = width / parts.size
    for ((i, stage) in parts.withIndex()) {
        val x = round((i + 0.5f) * gap * density) / density
        val length = stage.lineLength * scale * growth
        val y = if (stage == SleepStage.AWAKE) baseline - 0.6f - length else baseline + 0.6f
        drawRect(palette.stage(stage), Offset(x - lineWidth / 2, y), Size(lineWidth, length))
    }
    drawRect(palette.ink, Offset(0f, baseline - 0.6f), Size(width, 1.2f))
}

/** Three short lines, the key for one stage. */
@Composable
fun StageSwatch(stage: SleepStage, modifier: Modifier = Modifier) {
    val colors = palette
    Canvas(modifier.size(13.dp, 16.dp)) {
        inDp { _, _ ->
            val isAwake = stage == SleepStage.AWAKE
            val length = if (isAwake) 6f else stage.lineLength / 54 * 15 + 1
            for (x in listOf(2f, 6.5f, 11f)) {
                drawRect(colors.stage(stage), Offset(x - 1, if (isAwake) 3f else 0f), Size(2f, length))
            }
        }
    }
}
