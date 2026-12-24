package com.hussainn7.equilibrium.core.engine

import com.hussainn7.equilibrium.core.model.rounded
import kotlinx.serialization.Serializable
import kotlin.math.abs

/** The few words at the top of a day. Always available, with no model and no network. */
@Serializable
data class Brief(
    /** Two to four words. */
    val headline: String,
    /** One or two sentences on why. */
    val detail: String,
    /** What suits the rest of the day. Only for today. */
    val action: String? = null,
)

/** Written for the bad days first: calm, specific, and never alarming. */
object BriefEngine {
    /** From here on Today talks about the night ahead. */
    const val EVENING_HOUR = 20

    /** @param hidesScores names the range in words, for people who switched numbers off. */
    fun brief(day: DaySummary, isToday: Boolean, hour: Int, hidesScores: Boolean = false): Brief {
        val recovery = day.recovery ?: return withoutRecovery(day, isToday)
        val evening = isToday && hour >= EVENING_HOUR

        if (recovery.isCalibrating) {
            return Brief(
                headline = "Learning your usual",
                detail = "Night ${recovery.nightsOfData} of ${Baseline.RELIABLE_COUNT}. " +
                    "Scores settle once there’s enough to compare with.",
                action = if (isToday) range(day.balance, hidesScores) else null,
            )
        }

        if (day.flagged.isNotEmpty()) {
            val names = list(day.flagged.map { if (it == Vital.HRV) "HRV" else it.label.lowercase() })
            return Brief(
                headline = "Not your usual night",
                detail = "${names.replaceFirstChar(Char::uppercaseChar)} ${if (day.flagged.size == 1) "is" else "are"} " +
                    "outside your usual range. A short night, alcohol, heat or feeling run-down can do that.",
                action = when {
                    !isToday -> null
                    evening -> sleepGoal(day)
                    else -> "Keep today light and see how tomorrow looks."
                },
            )
        }

        return Brief(
            headline = headline(recovery.zone, day.balance, evening, isToday),
            detail = reason(recovery, day.sleep),
            action = if (isToday) action(day, evening, hidesScores) else null,
        )
    }

    private fun headline(zone: Zone, balance: BalanceResult, evening: Boolean, isToday: Boolean): String = when (balance.state) {
        BalanceState.OVER -> if (zone == Zone.LOW) "That was a lot" else "A big day"
        BalanceState.BALANCED -> "In balance"
        BalanceState.ROOM, BalanceState.UNKNOWN -> when {
            // Past a typical day but short of the range is not easy.
            evening || !isToday -> if (balance.isAboveTypical) "Nearly in balance" else "An easy day"
            zone == Zone.HIGH -> "Room to push"
            zone == Zone.MEDIUM -> "A steady day"
            else -> "Ease off today"
        }
    }

    private fun withoutRecovery(day: DaySummary, isToday: Boolean): Brief = when {
        day.sleep?.hasData == true -> Brief(
            headline = "Sleep is in",
            detail = "You slept ${duration(day.sleep.sleptMinutes)}. " +
                "No resting heart rate came with it, so there’s no recovery yet.",
        )
        isToday -> Brief("Waiting for last night", "Your day starts here once your band has synced.")
        else -> Brief("No sleep recorded", "Your band didn’t record this night.")
    }

    /** The one or two things that moved recovery most, in plain words. */
    private fun reason(recovery: RecoveryResult, sleep: SleepResult?): String {
        val isGood = recovery.score >= 58
        val ranked = if (isGood) {
            recovery.components.sortedByDescending { it.pull }.filter { it.pull > -0.01 }
        } else {
            recovery.components.sortedBy { it.pull }.filter { it.pull < 0.01 }
        }
        val sentences = ranked.mapNotNull { sentence(it, sleep) }
        return if (sentences.isEmpty()) "Everything is close to your usual." else sentences.take(2).joinToString(" ")
    }

    private fun sentence(component: RecoveryComponent, sleep: SleepResult?): String? = when (component.factor) {
        RecoveryFactor.HRV -> component.normal?.takeIf { it > 0 }?.let { normal ->
            val percent = ((component.value / normal - 1) * 100).rounded().toInt()
            if (abs(percent) < 4) {
                "Your HRV is right where it usually is."
            } else {
                "Your HRV is ${abs(percent)}% ${if (percent > 0) "above" else "below"} usual."
            }
        }
        RecoveryFactor.RESTING_HR -> component.normal?.let { normal ->
            val delta = (component.value - normal).rounded().toInt()
            if (delta == 0) {
                "Resting heart rate is at your usual ${normal.rounded().toInt()}."
            } else {
                "Resting heart rate is ${abs(delta)} bpm ${if (delta > 0) "above" else "below"} usual."
            }
        }
        RecoveryFactor.SLEEP -> sleep?.takeIf { it.hasData }?.let {
            val short = it.needMinutes - it.sleptMinutes
            if (short < 20) {
                "You got the sleep you needed."
            } else {
                "You slept ${duration(it.sleptMinutes)}, ${duration(short)} short of your need."
            }
        }
        RecoveryFactor.RESPIRATORY_RATE -> component.normal?.takeIf { component.value > it + 0.5 }?.let {
            "You breathed a little faster than usual."
        }
    }

    private fun action(day: DaySummary, evening: Boolean, hidesScores: Boolean): String = when {
        evening -> sleepGoal(day)
        day.balance.state == BalanceState.OVER -> "You’re past today’s range. An early night will help most."
        day.balance.state == BalanceState.BALANCED ->
            "You’re inside today’s range. You can stop here, or keep it easy."
        else -> range(day.balance, hidesScores)
    }

    private fun range(balance: BalanceResult, hidesScores: Boolean): String = when {
        !hidesScores ->
            "A load of ${balance.targetLow.rounded().toInt()}–${balance.targetHigh.rounded().toInt()} suits you today."
        balance.isRangeAboveTypical -> "More than a typical day suits you today."
        balance.isRangeBelowTypical -> "Less than a typical day suits you today."
        else -> "A typical day suits you today."
    }

    private fun sleepGoal(day: DaySummary): String {
        val need = day.sleep?.nextNeedMinutes ?: return "Sleep is what counts now."
        return "Sleep is what counts now. Aim for ${duration((need / 5).rounded() * 5)}."
    }

    fun duration(minutes: Double): String {
        val total = minutes.rounded().toInt()
        return when {
            total < 60 -> "$total min"
            total % 60 == 0 -> "${total / 60} h"
            else -> "${total / 60} h ${total % 60} min"
        }
    }

    internal fun list(items: List<String>): String =
        if (items.size < 2) items.joinToString() else items.dropLast(1).joinToString() + " and " + items.last()
}
