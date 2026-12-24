package com.hussainn7.equilibrium.core.ai

import kotlinx.serialization.Serializable

@Serializable
data class AiSettings(
    val choice: AiChoice = AiChoice.ON_DEVICE,
    /** The model picked per provider; missing means our default. */
    val models: Map<AiChoice, String> = emptyMap(),
    val localAddress: String = "",
    /** Providers the person agreed to send their numbers to. */
    val consented: Set<AiChoice> = emptySet(),
    /** Let the model word the explanation on Today. */
    val writesBrief: Boolean = true,
)
