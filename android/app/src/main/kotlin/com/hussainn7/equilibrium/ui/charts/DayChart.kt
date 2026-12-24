package com.hussainn7.equilibrium.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.inDp
import com.hussainn7.equilibrium.ui.design.palette

/**
 * The day under the finger. Charts read it only while drawing and titles only in their own
 * words, so nothing else is worked out again while a finger moves.
 */
@Stable
class ChartSelection {
    var day: String? by mutableStateOf(null)
}

@Composable
fun rememberChartSelection(): ChartSelection = remember { ChartSelection() }

/**
 * What all charts of days share: the frame, growing in, following a finger, and one sentence
 * for TalkBack. The drawing itself comes from [draw].
 *
 * @param labels the words on the right; the frame leaves room for the longest.
 * @param height of the drawing between the top and the baseline, in dp.
 * @param hasValueRow leaves room for [ChartPen.values].
 * @param spoken name and content in full sentences.
 */
@Composable
fun DayChart(
    days: ChartDays,
    labels: List<String>,
    selection: ChartSelection,
    spoken: String,
    height: Float,
    modifier: Modifier = Modifier,
    hasValueRow: Boolean = false,
    draw: ChartPen.(growth: Float) -> Unit,
) {
    val colors = palette
    val letters = rememberLettering()
    val growth = rememberGrowth()
    val gutter = remember(labels, letters) { letters.gutter(labels) }
    val footer = ChartDays.height(letters.size) + if (hasValueRow) ChartPen.valueRow(letters.size) else 0f
    val total = ChartFrame.top(letters.size) + height + footer
    fun frame(width: Float) = ChartFrame(width, total, days.count, letters.size, gutter, footer)

    Canvas(
        modifier.fillMaxWidth().height(total.dp).growsIn(growth)
            .scrub(target = { x, width -> frame(width).index(x) }) { x, width ->
                selection.day = x?.let { days.days.getOrNull(frame(width).index(it)) }
            }
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        inDp { width, _ -> ChartPen(this, frame(width), colors, letters).draw(growth.value) }
    }
}
