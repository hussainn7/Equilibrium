package com.hussainn7.equilibrium.ui.charts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.ThatFits
import com.hussainn7.equilibrium.ui.design.palette

/** What the finger is on: a day, or a time, and its value. */
data class ChartReading(val day: String, val value: String)

/**
 * The title of a chart. While a finger is on the chart, the day and value under it take the
 * place of the words on the right.
 *
 * @param idle the words on the right while nobody touches the chart.
 * @param widest the longest value to expect, so that nothing moves while a finger does.
 * @param widestDay the longest day or time to expect.
 * @param reading called only by the words it changes.
 */
@Composable
fun ChartTitle(
    title: String,
    modifier: Modifier = Modifier,
    idle: String = "",
    widest: String = "100",
    widestDay: String = "Wed 28 Sep",
    role: Role = Role.SECTION,
    reading: () -> ChartReading?,
) {
    val longest = ChartReading(widestDay, widest)
    ThatFits(
        {
            Row(Modifier.fillMaxWidth()) {
                Heading(title, role, Modifier.alignByBaseline())
                Spacer(Modifier.width(12.dp).weight(1f))
                Side(idle, longest, Alignment.CenterEnd, Modifier.alignByBaseline(), reading)
            }
        },
        {
            // Without words of its own the reading borrows the line of the title.
            if (idle.isEmpty()) {
                Box(contentAlignment = Alignment.CenterStart) {
                    Heading(title, role, Modifier.graphicsLayer { alpha = if (reading() == null) 1f else 0f })
                    reading()?.let { Reading(it) }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Heading(title, role)
                    Side(idle, longest, Alignment.CenterStart, reading = reading)
                }
            }
        },
        // Changes with every step of a finger, so it is drawn on its own.
        modifier = modifier.graphicsLayer(),
    )
}

@Composable
private fun Heading(title: String, role: Role, modifier: Modifier = Modifier) =
    Text(title, role, modifier.semantics { heading() }, weight = 600)

@Composable
private fun Side(idle: String, longest: ChartReading, edge: Alignment, modifier: Modifier = Modifier, reading: () -> ChartReading?) {
    Box(modifier, contentAlignment = edge) {
        Reading(longest, Modifier.alpha(0f).clearAndSetSemantics {})
        val current = reading()
        if (current != null) Reading(current) else Text(idle, Role.LABEL, color = palette.ink2, maxLines = 1)
    }
}

@Composable
private fun Reading(reading: ChartReading, modifier: Modifier = Modifier) {
    val colors = palette
    Text(
        buildAnnotatedString {
            append(reading.day)
            append("  ")
            withStyle(SpanStyle(colors.ink, fontWeight = FontWeight(600))) { append(reading.value) }
        },
        Role.LABEL, modifier, color = colors.ink2, maxLines = 1,
    )
}
