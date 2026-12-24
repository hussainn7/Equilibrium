package com.hussainn7.equilibrium.ui.body

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.charts.ChartScale
import com.hussainn7.equilibrium.ui.charts.ClockHours
import com.hussainn7.equilibrium.ui.charts.Growth
import com.hussainn7.equilibrium.ui.charts.growsIn
import com.hussainn7.equilibrium.ui.charts.rememberGrowth
import com.hussainn7.equilibrium.ui.charts.rememberLettering
import com.hussainn7.equilibrium.ui.design.Palette
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.ThatFits
import com.hussainn7.equilibrium.ui.design.inDp
import com.hussainn7.equilibrium.ui.design.palette

/** Usual bed and wake times on weekdays and at weekends, on one ruler of the night. */
@Composable
fun WeekHoursChart(week: WeekHours) {
    val scale = remember(week) { week.scale }
    val growth = rememberGrowth()
    Column(Modifier.growsIn(growth), Arrangement.spacedBy(16.dp)) {
        PartOfWeek("Weekdays", week.weekdays, scale, growth)
        PartOfWeek("Weekends", week.weekends, scale, growth)
        Axis(scale)
    }
}

/** From the earliest bedtime to the latest wake time, with a little air. */
private val WeekHours.scale: ChartScale
    get() {
        val parts = listOf(weekdays, weekends)
        val low = parts.minOf { minOf(it.hours.bed, it.usual?.bed?.start ?: it.hours.bed) }
        val high = parts.maxOf { maxOf(it.hours.wake, it.usual?.wake?.endInclusive ?: it.hours.wake) }
        return ChartScale.covering(low - 25..maxOf(high, low + 60) + 25, step = 120.0)
    }

@Composable
private fun PartOfWeek(name: String, part: WeekHours.Part, scale: ChartScale, growth: Growth) {
    val colors = palette
    val times = "${ClockHours.time(part.hours.bed)} – ${ClockHours.time(part.hours.wake)}"
    Column(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(8.dp)) {
        ThatFits(
            {
                Row(Modifier.fillMaxWidth()) {
                    Text(name, Role.ROW, Modifier.alignByBaseline())
                    Spacer(Modifier.width(12.dp).weight(1f))
                    Text(times, Role.ROW, Modifier.alignByBaseline(), weight = 600)
                }
            },
            {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(name, Role.ROW)
                    Text(times, Role.ROW, weight = 600)
                }
            },
        )
        Canvas(Modifier.fillMaxWidth().height(22.dp)) {
            inDp { width, height -> drawPart(part, scale, colors, width, height, growth.value) }
        }
    }
}

private fun DrawScope.drawPart(part: WeekHours.Part, scale: ChartScale, colors: Palette, width: Float, height: Float, growth: Float) {
    fun x(minutes: Double) = width * scale.position(minutes)
    if (part.usual != null) {
        for (range in listOf(part.usual.bed, part.usual.wake)) {
            val left = x(range.start)
            val right = x(range.endInclusive)
            drawRect(colors.band, Offset(left, 1f), Size(right - left, height - 2))
            for (edge in listOf(left, right)) drawRect(colors.spiritEdge, Offset(edge - 0.5f, 1f), Size(1f, height - 2))
        }
    }
    val bed = x(part.hours.bed)
    val wake = bed + (x(part.hours.wake) - bed) * growth
    drawRect(colors.steel, Offset(bed, height / 2 - 2.5f), Size(wake - bed, 5f))
    for (end in listOf(bed, wake)) drawRect(colors.ink, Offset(end - 0.8f, height / 2 - 8), Size(1.6f, 16f))
}

@Composable
private fun Axis(scale: ChartScale) {
    val colors = palette
    val letters = rememberLettering()
    val labels = remember(scale) { scale.ticks.map(ClockHours::axis) }
    Canvas(Modifier.fillMaxWidth().height((14 + letters.size).dp)) {
        inDp { width, _ ->
            drawRect(colors.ink, size = Size(width, 1f))
            var taken = Float.NEGATIVE_INFINITY
            scale.ticks.forEachIndexed { i, tick ->
                val x = width * scale.position(tick)
                drawRect(colors.tick, Offset(x - 0.5f, 0f), Size(1f, 7f))
                val wide = letters.width(labels[i])
                val left = (x - wide / 2).coerceAtMost(width - wide).coerceAtLeast(0f)
                if (left <= taken + 8) return@forEachIndexed
                taken = left + wide
                letters.draw(this, labels[i], Offset(left, 10f), colors.ink2)
            }
        }
    }
}
