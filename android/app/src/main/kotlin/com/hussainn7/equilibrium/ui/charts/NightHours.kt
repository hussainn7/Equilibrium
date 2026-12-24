package com.hussainn7.equilibrium.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.model.minutesBetween
import com.hussainn7.equilibrium.ui.design.inDp
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.shell.DayLabel
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** The clock under a night: bed and wake at the ends, full hours in between where they fit. */
@Composable
fun NightHours(start: Instant, end: Instant, modifier: Modifier = Modifier) {
    val colors = palette
    val letters = rememberLettering()
    val hours = remember(start, end) { oddHours(start, end) }
    Canvas(modifier.fillMaxWidth().height((letters.size + 13).dp)) {
        inDp { width, _ ->
            val top = 8f
            val bed = DayLabel.time(start)
            val wake = DayLabel.time(end)
            letters.draw(this, bed, Offset(0f, top), colors.ink2)
            letters.draw(this, wake, Offset(width, top), colors.ink2, anchor = Offset(1f, 0f))

            var free = letters.width(bed) + 10
            val last = width - letters.width(wake) - 10
            for (hour in hours) {
                val x = (minutesBetween(start, hour.toInstant()) / minutesBetween(start, end)).toFloat() * width
                val label = DayLabel.hour(hour.toLocalTime())
                val half = letters.width(label) / 2
                if (x - half < free || x + half > last) continue
                drawRect(colors.tick, Offset(x - 0.5f, 0f), Size(1f, 5f))
                letters.draw(this, label, Offset(x, top), colors.ink2, anchor = Offset(0.5f, 0f))
                free = x + half + 10
            }
        }
    }
}

/** Every second hour: 1, 3, 5 and so on. */
internal fun oddHours(start: Instant, end: Instant, zone: ZoneId = ZoneId.systemDefault()): List<ZonedDateTime> =
    generateSequence(start.atZone(zone).truncatedTo(ChronoUnit.HOURS).plusHours(1)) { it.plusHours(1) }
        .takeWhile { it.toInstant() < end }.filter { it.hour % 2 == 1 }.toList()
