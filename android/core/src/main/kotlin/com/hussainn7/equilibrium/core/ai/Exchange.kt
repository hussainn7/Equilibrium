package com.hussainn7.equilibrium.core.ai

import java.util.UUID

/** A question and its answer. */
data class Exchange(
    /** The day the question is about. */
    val day: String,
    val question: String,
    /** Grows sentence by sentence while a model writes. */
    val answer: String = "",
    val state: State = State.Writing,
    /** Null when the rules answered. */
    val source: AiChoice? = null,
    val id: String = UUID.randomUUID().toString(),
) {
    sealed interface State {
        data object Writing : State
        data object Done : State

        /** After [AiProblem.STOPPED] the sentences that had arrived are still in [answer]. */
        data class Failed(val problem: AiProblem, val message: String) : State
    }
}
