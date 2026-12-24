package com.hussainn7.equilibrium.ui.settings.you

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.engine.BriefEngine
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.settings.controls.AgeDial
import com.hussainn7.equilibrium.ui.settings.controls.Choices
import com.hussainn7.equilibrium.ui.settings.controls.FoldingRow
import com.hussainn7.equilibrium.ui.settings.controls.Hairline
import com.hussainn7.equilibrium.ui.settings.controls.MaxHeartRateDial
import com.hussainn7.equilibrium.ui.settings.controls.RowSection
import com.hussainn7.equilibrium.ui.settings.controls.SleepNeedDial
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalRepository
import kotlin.math.roundToInt

private enum class Item { AGE, HEART, SLEEP }

/** Three values the scores are built on. Each opens in place, one at a time. */
@Composable
fun AboutYou() {
    val settings = LocalApp.current.settings
    var open by rememberSaveable { mutableStateOf<Item?>(null) }
    fun toggle(item: Item) {
        open = item.takeIf { it != open }
    }
    val bpm = settings.analysis.load.maxHR.roundToInt()
    RowSection("You") {
        FoldingRow("Age", "${settings.age}", open == Item.AGE, { toggle(Item.AGE) }) {
            AgeDial()
            Explained("Only used to estimate your maximum heart rate.")
        }
        Hairline()
        FoldingRow(
            "Maximum heart rate", if (settings.maxHeartRate != null) "$bpm bpm" else "$bpm bpm, from your age",
            open == Item.HEART, { toggle(Item.HEART) },
        ) { HeartRate(bpm, isOwn = settings.maxHeartRate != null) }
        Hairline()
        FoldingRow("Sleep need", BriefEngine.duration(settings.sleepNeedMinutes), open == Item.SLEEP, { toggle(Item.SLEEP) }) {
            SleepNeedDial()
            Explained("What you need on an ordinary night. After short nights the app adds up to one hour.")
        }
    }
}

@Composable
private fun HeartRate(bpm: Int, isOwn: Boolean) {
    val repository = LocalRepository.current
    Choices(
        listOf(false to "From my age", true to "My own"), isOwn,
        { own -> repository.updateSettings { it.copy(maxHeartRate = bpm.takeIf { own }) } },
        Modifier.padding(start = margin, end = margin, bottom = 18.dp),
    )
    if (isOwn) MaxHeartRateDial()
    Explained(
        "Load counts how close your heart gets to this. The estimate is 208 minus 0.7 times your age. " +
            "If you know yours from a hard effort or a test, set it here.",
    )
}

@Composable
private fun Explained(text: String) = SmallPrint(text, Modifier.padding(start = margin, end = margin, top = 14.dp, bottom = 20.dp))
