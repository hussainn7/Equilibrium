package com.hussainn7.equilibrium.ui.settings.controls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.data.Settings
import com.hussainn7.equilibrium.ui.design.DurationText
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalRepository
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * A dial with its value in large figures. The new value counts once the dial has come to
 * rest, because every change works out all days again.
 */
@Composable
private fun DialEditor(
    name: String,
    value: Int,
    scale: DialScale,
    spoken: (Int) -> String,
    onSave: (Int) -> Unit,
    shown: @Composable (Int) -> Unit,
) {
    var draft by remember { mutableStateOf<Int?>(null) }
    val save by rememberUpdatedState { draft?.takeIf { it != value }?.let(onSave) }
    LaunchedEffect(draft) {
        delay(400)
        save()
    }
    DisposableEffect(Unit) { onDispose { save() } }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = margin).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            shown(draft ?: value)
        }
        ScaleDial(name, draft ?: value, { draft = it }, scale, spoken = spoken)
    }
}

/** @param isAssumed nobody has said the age yet, so the one shown is only a start. */
@Composable
fun AgeDial(isAssumed: Boolean = false) {
    val repository = LocalRepository.current
    DialEditor(
        "Age", LocalApp.current.settings.age, ages, spoken = { "$it years" },
        onSave = { age -> repository.updateSettings { it.copy(age = age) } },
    ) { age ->
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("$age", Role.VALUE)
            Text(if (isAssumed && age == Settings().age) "assumed until you change it" else "years", Role.LABEL, color = palette.ink2)
        }
    }
}

@Composable
fun MaxHeartRateDial() {
    val repository = LocalRepository.current
    DialEditor(
        "Maximum heart rate", LocalApp.current.settings.analysis.load.maxHR.roundToInt(), heartRates,
        spoken = { "$it beats per minute" }, onSave = { bpm -> repository.updateSettings { it.copy(maxHeartRate = bpm) } },
    ) { bpm ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$bpm", Role.VALUE, Modifier.alignByBaseline())
            Text("bpm", Role.LABEL, Modifier.alignByBaseline(), color = palette.ink2)
        }
    }
}

@Composable
fun SleepNeedDial() {
    val repository = LocalRepository.current
    DialEditor(
        "Sleep need", LocalApp.current.settings.sleepNeedMinutes.roundToInt(), sleepNeeds,
        spoken = { "${it / 60} hours ${it % 60} minutes" },
        onSave = { minutes -> repository.updateSettings { it.copy(sleepNeedMinutes = minutes.toDouble()) } },
    ) { DurationText(it.toDouble(), Role.VALUE) }
}

private val ages = DialScale(12..100)
private val heartRates = DialScale(120..230)
private val sleepNeeds = DialScale(300..660, step = 6, major = 60) { "${it / 60} h" }
