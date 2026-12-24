package com.hussainn7.equilibrium.ui.notes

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.engine.FactorEffect
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.SmallGauge
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.gaugePosition
import com.hussainn7.equilibrium.ui.design.isLargeText
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
import com.hussainn7.equilibrium.ui.shell.Kept
import com.hussainn7.equilibrium.ui.shell.LocalApp

private val kept = Kept { Findings.of(it) }

/** What the notes say about recovery, with honest counts. */
@Composable
internal fun NotesOverview() {
    val findings = kept.current() ?: return
    val nights = findings.nights
    Part("What your notes say", trailing = if (nights == 0) "" else "$nights ${if (nights == 1) "night" else "nights"} noted") {
        if (findings.effects.isEmpty()) {
            Text(
                if (findings.waiting.isEmpty()) {
                    "Nothing to compare yet. After three nights with something and three without it, the difference in your recovery shows here."
                } else {
                    "Not enough to compare yet. It takes three nights with something and three without it."
                },
                Role.REASON,
            )
        } else {
            Column { Effects(findings.effects, findings.usual.takeUnless { isLargeText }) }
        }
    }
    if (findings.waiting.isNotEmpty()) {
        Part("Still counting") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (item in findings.waiting) {
                    Column(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(2.dp)) {
                        Text(item.factor.label, Role.ROW)
                        SmallPrint(item.words)
                    }
                }
            }
        }
    }
    SmallPrint(
        "This is a pattern in your notes, not proof of a cause. Only days you answered count.",
        Modifier.padding(start = margin, end = margin, top = 22.dp, bottom = 40.dp),
    )
}

/** @param usual null when there is no room or no range for the gauges. */
@Composable
private fun Effects(effects: List<FactorEffect>, usual: ClosedFloatingPointRange<Double>?) {
    val showsScores = !LocalApp.current.settings.hideScores
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clearAndSetSemantics {}) {
        Text("Recovery after it", Role.AXIS, Modifier.weight(1f), color = palette.ink2)
        if (usual != null) {
            Row(Modifier.width(GAUGE), Arrangement.SpaceBetween) {
                Text("Lower", Role.AXIS, color = palette.ink2)
                Text("Higher", Role.AXIS, color = palette.ink2)
            }
        }
    }
    for (effect in effects) {
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
        Row(
            Modifier.fillMaxWidth().padding(vertical = 11.dp).semantics(mergeDescendants = true) {},
            Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                Text(effect.factor.label, Role.ROW)
                SmallPrint(differenceWords(effect, showsScores))
            }
            if (usual != null) {
                SmallGauge(
                    gaugePosition(effect.averageWith, usual.start, usual.endInclusive), Modifier.width(GAUGE),
                    usual = gaugePosition(effect.averageWithout, usual.start, usual.endInclusive),
                )
            }
        }
    }
    if (usual != null) {
        Text(
            "The bubble is your recovery after it, the line below it your recovery on other nights. Yellow is your usual range.",
            Role.AXIS, Modifier.padding(top = 12.dp).clearAndSetSemantics {}, color = palette.ink2,
        )
    }
}

private val GAUGE = 118.dp
