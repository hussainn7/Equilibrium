package com.hussainn7.equilibrium.core.ai

import com.hussainn7.equilibrium.core.engine.Baseline
import com.hussainn7.equilibrium.core.engine.BriefEngine
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.RecoveryFactor
import com.hussainn7.equilibrium.core.engine.Stats
import com.hussainn7.equilibrium.core.engine.Zone
import com.hussainn7.equilibrium.core.model.rounded
import kotlin.math.abs

/** Answers to the fixed questions, for phones without a model. */
object RuleAnswers {
    enum class Question(val text: String) {
        WHY_RECOVERY("Why is my recovery what it is?"),
        TODAY("How hard should I go today?"),
        SLEEP("How is my sleep?"),
        WEEK("How was my week?"),
    }

    /**
     * @param history earlier days, oldest first.
     * @param hour from the evening on, the night ahead matters more than the load.
     * @param hidesScores for people who chose words instead of scores.
     */
    fun answer(
        question: Question,
        day: DaySummary,
        history: List<DaySummary>,
        hour: Int = 12,
        hidesScores: Boolean = false,
    ): String = when (question) {
        Question.WHY_RECOVERY -> why(day, hidesScores)
        Question.SLEEP -> sleep(day)
        Question.TODAY ->
            BriefEngine.brief(day, isToday = true, hour, hidesScores).run { listOfNotNull(detail, action).joinToString(" ") }
        Question.WEEK -> week(history + day, hidesScores)
    }

    private fun why(day: DaySummary, hidesScores: Boolean): String {
        val recovery = day.recovery ?: return "There is no recovery score for this day."
        if (recovery.isCalibrating) {
            return "Your score gets personal after ${Baseline.RELIABLE_COUNT} nights. You have ${recovery.nightsOfData}."
        }
        val moved = RecoveryExplainer.points(recovery).filter { abs(it.points) >= 2 }
        val extra = RecoveryExplainer.extraLoss(recovery)
        val opening = "Recovery is ${if (hidesScores) recovery.zone.name.lowercase() else recovery.score}."
        val reasons = when {
            moved.isEmpty() && extra == 0 -> listOf("Everything is close to your usual.")
            hidesScores -> inWords(moved, extra)
            else -> listOf(sentence(inPoints(moved, extra)))
        }
        return (listOf(opening) + reasons).joinToString(" ")
    }

    private fun inPoints(moved: List<FactorPoints>, extra: Int): List<String> = buildList {
        moved.mapTo(this) { (component, exact) ->
            val points = exact.rounded().toInt()
            "${name(component.factor)} ${if (points < 0) "took ${-points} points off" else "added $points points"}"
        }
        if (extra > 0) add("$OTHER_VITALS took $extra points off")
    }

    private fun inWords(moved: List<FactorPoints>, extra: Int): List<String> {
        val (lowered, raised) = moved.partition { it.points < 0 }.toList().map { side -> side.map { name(it.component.factor) } }
        return listOf(
            lowered + listOfNotNull(OTHER_VITALS.takeIf { extra > 0 }) to "lowered it",
            raised to "raised it",
        ).filter { it.first.isNotEmpty() }.map { (names, verb) -> sentence(names, " $verb") }
    }

    private fun sentence(items: List<String>, ending: String = ""): String =
        BriefEngine.list(items).replaceFirstChar(Char::uppercaseChar) + ending + "."

    private fun sleep(day: DaySummary): String {
        val night = day.sleep?.takeIf { it.hasData } ?: return "No sleep was recorded."
        val slept = "You slept ${BriefEngine.duration(night.sleptMinutes)} of the ${BriefEngine.duration(night.needMinutes)} you needed."
        if (night.debtMinutes < 60) return slept
        return "$slept You are ${BriefEngine.duration(night.debtMinutes)} behind over the last days."
    }

    /** Seven days against the four weeks before. */
    private fun week(days: List<DaySummary>, hidesScores: Boolean): String {
        val last = days.takeLast(7)
        val recovery = last.mapNotNull { it.recovery?.score?.toDouble() }
        if (recovery.size < 4) return "There are not enough nights this week for a review."
        val before = days.dropLast(7).takeLast(28).mapNotNull { it.recovery?.score?.toDouble() }
        val slept = last.mapNotNull { day -> day.sleep?.takeIf { it.hasData }?.sleptMinutes }
        return buildList {
            val average = Stats.mean(recovery)
            add("Your average recovery was ${if (hidesScores) Zone.of(average).name.lowercase() else average.rounded().toInt()}.")
            if (before.size >= 14) {
                val change = (average - Stats.mean(before)).rounded().toInt()
                val points = if (hidesScores) "" else "${abs(change)} points "
                add(
                    if (abs(change) < 3) {
                        "That is in line with the four weeks before."
                    } else {
                        "That is $points${if (change > 0) "above" else "below"} the four weeks before."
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

    private const val OTHER_VITALS = "blood oxygen or skin temperature"
}
