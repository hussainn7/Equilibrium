package com.hussainn7.equilibrium.ui.trends

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.engine.FactorEffect
import com.hussainn7.equilibrium.ui.charts.Prose
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.ThatFits
import com.hussainn7.equilibrium.ui.design.palette
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * How recovery differed after days with a note. Counts are always shown and nothing here
 * claims a cause.
 *
 * @param effects clearest first.
 */
@Composable
fun FromYourNotes(effects: List<FactorEffect>, showsScores: Boolean) {
    Part("From your notes") {
        if (effects.isEmpty()) {
            Prose(
                "Note what a day was like, such as a late meal or alcohol. After three nights with it and three without, " +
                    "the difference in your recovery shows here.",
            )
            return@Part
        }
        Column {
            Text("Recovery the morning after", Role.LABEL, Modifier.padding(bottom = 8.dp), color = palette.ink2)
            for (effect in effects) {
                Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
                EffectRow(effect.factor.label, effectWords(effect, showsScores))
            }
        }
        Prose("Counted over all your noted nights. It shows a pattern, not a cause.")
    }
}

@Composable
private fun EffectRow(name: String, words: String) {
    ThatFits(
        {
            Row(Modifier.fillMaxWidth()) {
                Text(name, Role.ROW, Modifier.alignByBaseline(), weight = 600)
                Spacer(Modifier.width(12.dp).weight(1f))
                Text(words, Role.LABEL, Modifier.alignByBaseline(), color = palette.ink2)
            }
        },
        {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, Role.ROW, weight = 600)
                Text(words, Role.LABEL, color = palette.ink2)
            }
        },
        modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp).semantics(mergeDescendants = true) {},
    )
}

/** "12 lower, 8 nights". Differences below three points are noise. */
internal fun effectWords(effect: FactorEffect, showsScores: Boolean): String {
    val points = effect.delta.roundToInt()
    val nights = "${effect.daysWith} nights"
    if (abs(points) < 3) return "no clear difference, $nights"
    val direction = if (points < 0) "lower" else "higher"
    return if (showsScores) "${abs(points)} $direction, $nights" else "$direction, $nights"
}
