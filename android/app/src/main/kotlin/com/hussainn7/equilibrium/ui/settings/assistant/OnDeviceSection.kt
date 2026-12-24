package com.hussainn7.equilibrium.ui.settings.assistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ai.Assistant
import com.hussainn7.equilibrium.ai.AssistantState
import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.core.ai.OnDeviceStatus
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.PrimaryButton
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.settings.about.Paragraph
import com.hussainn7.equilibrium.ui.settings.controls.Notice
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
import com.hussainn7.equilibrium.ui.settings.controls.WorkingMark
import kotlin.math.roundToInt

/** Google's model: ready, one download away, or an honest reason why not. */
@Composable
internal fun OnDeviceSection(assistant: Assistant, state: AssistantState) {
    // Whoever opens this page wants to know.
    KeepOnDeviceCurrent(assistant, AiChoice.ON_DEVICE)
    val status = state.onDevice
    val isChosen = state.settings.choice == AiChoice.ON_DEVICE
    Opening(status.title, status.advice(state.duties), isNews = true)
    EngravedRule()
    Paragraph("What it is", AiChoice.ON_DEVICE.pitch)
    if (status == OnDeviceStatus.READY) {
        UseSection(assistant, state, AiChoice.ON_DEVICE)
        EngravedRule()
        return
    }
    Column(Modifier.padding(horizontal = margin, vertical = 18.dp), Arrangement.spacedBy(10.dp)) {
        state.failure?.takeIf { it.choice == AiChoice.ON_DEVICE }?.let { Notice(it.words) }
        val progress = state.downloadProgress
        when {
            progress != null -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                WorkingMark()
                SmallPrint("Downloading, ${(progress * 100).roundToInt()}%. You can leave this screen.")
            }
            status == OnDeviceStatus.CAN_DOWNLOAD -> PrimaryButton("Download the model", { assistant.downloadModel() })
            status != OnDeviceStatus.CHECKING -> QuietButton("Look again", { assistant.refreshStatus() })
        }
        if (status != OnDeviceStatus.CHECKING) {
            SmallPrint(if (isChosen) "As soon as it’s ready, it takes over by itself." else "You can choose it once it’s ready.")
        }
    }
}
