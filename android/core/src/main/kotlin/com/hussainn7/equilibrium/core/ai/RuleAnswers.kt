package com.hussainn7.equilibrium.core.ai

import com.hussainn7.equilibrium.core.engine.Baseline
import com.hussainn7.equilibrium.core.engine.BriefEngine
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.RecoveryFactor
import com.hussainn7.equilibrium.core.engine.Stats
import com.hussainn7.equilibrium.core.model.rounded
import kotlin.math.abs

/** Answers to the fixed questions, for phones without a model. */
object RuleAnswers {
    enum class Question(val text: String) {
        WHY_RECOVERY("Why is my recovery what it is?"),
        TODAY("What suits today?"),
        SLEEP("How is my sleep?"),
        WEEK("How was my week?"),
    }

    /** @param history earlier days, oldest first. */
    fun answer(question: Question, day: DaySummary, history: List<DaySummary>): String = when (question) {
        Question.WHY_RECOVERY -> why(day)
        Question.SLEEP -> sleep(day)
        Question.TODAY -> BriefEngine.brief(day, isToday = true, hour = 12).run { listOfNotNull(detail, action).joinToString(" ") }
        Question.WEEK -> week(history + day)
    }

    private fun why(day: DaySummary): String {
        val recovery = day.recovery ?: return "There is no recovery score for this day."
        if (recovery.isCalibrating) {
            return "Your score gets personal after ${Baseline.RELIABLE_COUNT} nights. You have ${recovery.nightsOfData}."
        }
        val parts = RecoveryExplainer.points(recovery).filter { abs(it.points) >= 2 }.map { (component, exact) ->
            val points = exact.rounded().toInt()
            "${name(component.factor)} ${if (points < 0) "took ${-points} points off" else "added $points points"}"
        }.toMutableList()
        val extra = RecoveryExplainer.extraLoss(recovery)
        if (extra > 0) parts += "blood oxygen or skin temperature took $extra points off"
        if (parts.isEmpty()) return "Recovery is ${recovery.score}. Everything is close to your usual."
        return "Recovery is ${recovery.score}. ${BriefEngine.list(parts).replaceFirstChar(Char::uppercaseChar)}."
    }

    private fun sleep(day: DaySummary): String {
        val night = day.sleep?.takeIf { it.hasData } ?: return "No sleep was recorded."
        val slept = "You slept ${BriefEngine.duration(night.sleptMinutes)} of the ${BriefEngine.duration(night.needMinutes)} you needed."
        if (night.debtMinutes < 60) return slept
        return "$slept You are ${BriefEngine.duration(night.debtMinutes)} behind over the last days."
    }

    /** Seven days against the four weeks before. */
    private fun week(days: List<DaySummary>): String {
        val last = days.takeLast(7)
        val recovery = last.mapNotNull { it.recovery?.score?.toDouble() }
        if (recovery.size < 4) return "There are not enough nights this week for a review."
        val before = days.dropLast(7).takeLast(28).mapNotNull { it.recovery?.score?.toDouble() }
        val slept = last.mapNotNull { day -> day.sleep?.takeIf { it.hasData }?.sleptMinutes }
        return buildList {
            add("Your average recovery was ${Stats.mean(recovery).rounded().toInt()}.")
            if (before.size >= 14) {
                val change = (Stats.mean(recovery) - Stats.mean(before)).rounded().toInt()
                add(
                    if (abs(change) < 3) {
                        "That is in line with the four weeks before."
                    } else {
                        "That is ${abs(change)} points ${if (change > 0) "above" else "below"} the four weeks before."
                    },
                )
            }
            if (slept.size >= 4) add("You slept ${BriefEngine.duration(Stats.mean(slept))} a night.")
        }.joinToString(" ")
    }

    private fun name(factor: RecoveryFactor): String = when (factor) {
        RecoveryFactor.HRV -> "heart rate variability"
        RecoveryFactor.RESTING_HR -> "resting heart rate"
        RecoveryFactor.SLEEP -> "sleep"
        RecoveryFactor.RESPIRATORY_RATE -> "breathing rate"
    }
}
