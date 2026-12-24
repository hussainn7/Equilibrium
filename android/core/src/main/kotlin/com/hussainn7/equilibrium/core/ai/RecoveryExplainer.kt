package com.hussainn7.equilibrium.core.ai

import com.hussainn7.equilibrium.core.engine.RecoveryComponent
import com.hussainn7.equilibrium.core.engine.RecoveryResult
import com.hussainn7.equilibrium.core.model.rounded

/** Points a factor added to the score, or took off when negative. */
data class FactorPoints(val component: RecoveryComponent, val points: Double)

/**
 * How much each factor moved the score, in points. This answers "why is my
 * recovery low" exactly and without any model.
 */
object RecoveryExplainer {
    /** Largest loss first. */
    fun points(result: RecoveryResult): List<FactorPoints> =
        result.components.map { FactorPoints(it, it.pull * 100) }.sortedBy { it.points }

    /**
     * Points the engine takes off outside the weighted sum, for low blood oxygen
     * or high skin temperature. Zero on most nights.
     */
    fun extraLoss(result: RecoveryResult): Int {
        val sum = result.components.sumOf { it.score * it.weight } * 100
        val loss = (sum - result.score).rounded().toInt()
        return if (loss >= 2) loss else 0
    }
}
