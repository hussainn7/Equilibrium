package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text

/**
 * @param text null while there is none.
 * @param isExpected a model is ready and may still write.
 */
data class WrittenReason(val text: String?, val isExpected: Boolean)

/**
 * The sentences under the verdict. A model may word them better a moment later, so room for
 * its text is kept from the start and nothing below ever moves.
 */
@Composable
fun ReasonText(rules: String, written: WrittenReason, modifier: Modifier = Modifier) {
    val shown by animateFloatAsState(if (written.text != null) 1f else 0f, tween(250), label = "reason")
    Layout(
        contents = listOf(
            { Text(rules.keepingUnits, Role.REASON) },
            { written.text?.let { Text(it.keepingUnits, Role.REASON) } },
        ),
        modifier.fillMaxWidth(),
    ) { (ownText, modelText), constraints ->
        val own = ownText.first().measure(constraints)
        val model = modelText.firstOrNull()?.measure(constraints)
        val lines = if (fontScale >= 1.6f) 5 else 3
        val room = if (written.isExpected) maxOf(own.height, (26.sp * lines).roundToPx() - 16.dp.roundToPx()) else own.height
        val height = room + 36.dp.roundToPx()
        // Too long for the room: the rules' sentences stay.
        val fitting = model?.takeIf { it.height + 8.dp.roundToPx() <= height }
        layout(constraints.maxWidth, height) {
            if (fitting == null) {
                own.place(0, 0)
            } else {
                if (shown < 1f) own.placeWithLayer(0, 0) { alpha = 1 - shown }
                fitting.placeWithLayer(0, 0) { alpha = shown }
            }
        }
    }
}
