package com.hussainn7.equilibrium.ai

import com.hussainn7.equilibrium.core.ai.OnDeviceStatus
import kotlinx.coroutines.flow.Flow

/** A language model that is part of the phone. */
interface OnDeviceModel {
    suspend fun status(): OnDeviceStatus

    /** Fetches the model, which is large. Emits how far it is, from 0 to 1. */
    fun download(): Flow<Float>

    /** Emits the answer piece by piece. */
    fun answer(system: String, prompt: String): Flow<String>
}
