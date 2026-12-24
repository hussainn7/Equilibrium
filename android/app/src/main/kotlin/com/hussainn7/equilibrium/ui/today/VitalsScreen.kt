package com.hussainn7.equilibrium.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.engine.VitalReading
import com.hussainn7.equilibrium.ui.charts.DetailHead
import com.hussainn7.equilibrium.ui.charts.Prose
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.SmallGauge
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.ThatFits
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.pressable
import com.hussainn7.equilibrium.ui.shell.DetailScreen
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Route
import com.hussainn7.equilibrium.ui.today.night.MissingWords
import com.hussainn7.equilibrium.ui.today.night.meaning
import com.hussainn7.equilibrium.ui.today.night.place
import com.hussainn7.equilibrium.ui.today.night.rangeText
import com.hussainn7.equilibrium.ui.today.night.title
import com.hussainn7.equilibrium.ui.today.night.valueText
import com.hussainn7.equilibrium.ui.today.night.verdict
import com.hussainn7.equilibrium.ui.today.night.vitalsReason
import com.hussainn7.equilibrium.ui.today.night.vitalsVerdict
import com.hussainn7.equilibrium.ui.today.night.words

@Composable
fun VitalsScreen(day: String) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val summary = app.summary(day)
    val vitals = summary?.vitals.orEmpty()
    val isMeasured = vitals.any { it.value != null }
    DetailScreen("Vitals", day) {
        DetailHead(vitalsVerdict(vitals), vitalsReason(summary, isToday = day == app.today))
        for (reading in vitals) {
            // With none at all, the head has said why.
            val missing = if (isMeasured) MissingWords.vital(reading.vital, app.settings.source) else reading.vital.meaning
            VitalRow(reading, missing) { navigator.open(Route.VitalDetail(reading.vital, day)) }
            EngravedRule()
        }
        Part("How this is worked out") {
            Prose(
                "Your usual is where nearly all of your last 30 nights were. One value outside it is common. You only get a " +
                    "heads-up when two are out on the same night, or the same one two nights in a row.",
            )
            Prose(app.settings.source.words)
        }
        MedicalNote()
    }
}

/**
 * One vital: its name and value, the gauge, and what it is in a sentence.
 *
 * @param missing takes the place of that sentence when there is no value.
 */
@Composable
private fun VitalRow(reading: VitalReading, missing: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(onClick).semantics { stateDescription = reading.verdict }
            .padding(horizontal = margin, vertical = 16.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
            ThatFits(
                {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        NameAndValue(reading)
                        Spacer(Modifier.weight(1f).width(12.dp))
                        if (reading.value != null) SmallGauge(reading.place, Modifier.width(118.dp), isOpen = reading.place == null)
                    }
                },
                { NameAndValue(reading) },
            )
            Text(if (reading.value == null) missing else reading.vital.meaning, Role.LABEL, color = palette.ink2)
        }
        Icon(IconKind.RIGHT, color = palette.tick)
    }
}

@Composable
private fun NameAndValue(reading: VitalReading) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(reading.vital.title, Role.ROW, weight = 600)
        val value = reading.valueText
        val low = reading.low
        val high = reading.high
        when {
            reading.value == null -> Text("Not measured", Role.LABEL, color = palette.ink2)
            value == null -> Text("Learning your usual", Role.LABEL, color = palette.ink2)
            else -> ValueAndUsual(value, if (low == null || high == null) "learning" else "usual ${reading.vital.rangeText(low, high)}")
        }
    }
}

/** Said once, where it belongs, without alarm. */
@Composable
fun MedicalNote() {
    Text(
        "These are wellness estimates, not medical advice. If you feel unwell, talk to a doctor, whatever the numbers say.",
        Role.LABEL, Modifier.padding(horizontal = margin, vertical = 22.dp), color = palette.ink2,
    )
}
