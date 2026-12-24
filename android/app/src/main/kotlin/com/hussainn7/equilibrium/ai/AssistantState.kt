package com.hussainn7.equilibrium.ai

import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.core.ai.AiModel
import com.hussainn7.equilibrium.core.ai.AiProblem
import com.hussainn7.equilibrium.core.ai.AiSettings
import com.hussainn7.equilibrium.core.ai.Exchange
import com.hussainn7.equilibrium.core.ai.OnDeviceStatus

/** Everything screens need to know about the assistant, as of one moment. */
data class AssistantState(
    val settings: AiSettings = AiSettings(),
    val onDevice: OnDeviceStatus = OnDeviceStatus.CHECKING,
    /** From 0 to 1 while the model for this phone is being downloaded. */
    val downloadProgress: Float? = null,
    /** Choices with a key, a sign-in or an address. */
    val connected: Set<AiChoice> = emptySet(),
    /** The choice that is being connected right now. */
    val connecting: AiChoice? = null,
    /** Why the last try to connect or download failed. Gone with the next try. */
    val failure: ConnectFailure? = null,
    /** Models of the chosen provider, once loaded. */
    val models: List<AiModel> = emptyList(),
    val exchanges: List<Exchange> = emptyList(),
) {
    /** True when free questions can be asked and explanations written. */
    val isReady: Boolean get() = isReady(settings.choice)

    /** Who writes right now. The rules step in for a model that isn't ready. */
    val writer: AiChoice get() = if (isReady) settings.choice else AiChoice.OFF

    fun isReady(choice: AiChoice): Boolean = when (choice) {
        AiChoice.OFF -> false
        AiChoice.ON_DEVICE -> onDevice == OnDeviceStatus.READY
        else -> choice in connected && !needsConsent(choice)
    }

    fun needsConsent(choice: AiChoice): Boolean = choice.sendsDataToCompany && choice !in settings.consented
}

data class ConnectFailure(val choice: AiChoice, val problem: AiProblem, val message: String)
