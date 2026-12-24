package com.hussainn7.equilibrium.core.ai

import com.hussainn7.equilibrium.core.engine.BalanceResult
import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.engine.BriefEngine
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.FactorEffect
import com.hussainn7.equilibrium.core.engine.RecoveryFactor
import com.hussainn7.equilibrium.core.engine.RecoveryResult
import com.hussainn7.equilibrium.core.engine.SleepResult
import com.hussainn7.equilibrium.core.engine.Vital
import com.hussainn7.equilibrium.core.model.JournalFactor
import com.hussainn7.equilibrium.core.model.rounded
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/** Turns a day into finished statements. Word for word the same as on iOS; the shared fixtures check it. */
class DailyContextBuilder private constructor(private val hidesScores: Boolean) {
    private fun build(
        day: DaySummary,
        history: List<DaySummary>,
        journal: Set<JournalFactor>,
        effects: List<FactorEffect>,
    ): DailyContext {
        val facts = LinkedHashMap<String, String>()
        day.recovery?.let { facts += recovery(it, yesterday = history.lastOrNull()?.recovery) }
        day.sleep?.takeIf { it.hasData }?.let { facts += sleep(it) }
        if (day.balance.state != BalanceState.UNKNOWN) facts += load(day.balance)
        for (vital in day.flagged) {
            val text = unusual(day, vital, plain = facts[vital.key]) ?: continue
            // Replaces the plain line, and moves to the end with the other unusual ones.
            facts -= vital.key
            facts[vital.key] = text
        }
        if (journal.isNotEmpty()) facts += notes(journal, effects)
        return DailyContext(day.date, facts.map { Fact(it.key, it.value) }, (history.takeLast(6) + day).map(::row), hidesScores)
    }

    private fun recovery(result: RecoveryResult, yesterday: RecoveryResult?): Map<String, String> = buildMap {
        put(
            "recovery",
            buildString {
                if (!hidesScores) append("${result.score} of 100, ")
                append(result.zone.word)
                if (yesterday != null) append(", yesterday ${if (hidesScores) yesterday.zone.word else yesterday.score}")
                if (result.isCalibrating) append(", still learning what is normal, ${result.nightsOfData} nights so far")
            },
        )
        if (!result.isCalibrating) {
            for ((component, points) in RecoveryExplainer.points(result)) {
                val normal = component.normal ?: continue
                val vital = vital(component.factor) ?: continue
                val effect = points.rounded().toInt()
                val change = when {
                    effect <= -2 -> ", lowers recovery${by(-effect)}"
                    effect >= 2 -> ", raises recovery${by(effect)}"
                    else -> ""
                }
                put(vital.key, "${measured(component.value, vital)}, normal ${measured(normal, vital)}$change")
            }
        }
        val extra = RecoveryExplainer.extraLoss(result)
        if (extra > 0) put("otherVitals", "blood oxygen or skin temperature lowers recovery${by(extra)}")
    }

    /** " by 5 points", which is a score too. */
    private fun by(points: Int): String = if (hidesScores) "" else " by $points points"

    private fun sleep(night: SleepResult): Map<String, String> = buildMap {
        val slept = BriefEngine.duration(night.sleptMinutes)
        val score = if (hidesScores) "" else ", ${number(night.score, 0)}%"
        put("sleep", "$slept of ${BriefEngine.duration(night.needMinutes)} needed$score")
        if (night.debtMinutes >= 60) put("sleepDebt", BriefEngine.duration(night.debtMinutes))
        night.consistency?.takeIf { it < 60 }?.let {
            put("bedtime", "less regular than usual" + if (hidesScores) "" else ", ${number(it, 0)} of 100")
        }
    }

    private fun load(balance: BalanceResult): Map<String, String> = buildMap {
        put("load", if (hidesScores) inWords(balance) else inNumbers(balance))
        balance.weekRatio?.takeIf { it > 1.15 }?.let {
            put("loadTrend", "last 7 days ${((it - 1) * 100).rounded().toInt()}% above the last 28 days")
        }
    }

    private fun inNumbers(balance: BalanceResult): String {
        val range = "${number(balance.targetLow, 0)} to ${number(balance.targetHigh, 0)}"
        return "${number(balance.load, 0)} so far, range for today $range, state ${balance.state.word}"
    }

    private fun inWords(balance: BalanceResult): String {
        val place = when (balance.state) {
            BalanceState.OVER -> "past the range for today"
            BalanceState.BALANCED -> "inside the range for today"
            BalanceState.ROOM, BalanceState.UNKNOWN -> "not at the range for today yet"
        }
        val size = if (balance.isRangeAboveTypical) "more than" else if (balance.isRangeBelowTypical) "less than" else "like"
        return "$place, which is $size a typical day"
    }

    /** HRV and resting heart rate already have their normal beside them. */
    private fun unusual(day: DaySummary, vital: Vital, plain: String?): String? {
        if (vital == Vital.HRV || vital == Vital.RESTING_HR) return null
        val reading = day.vital(vital) ?: return null
        val value = reading.value ?: return null
        val low = reading.low ?: return null
        val high = reading.high ?: return null
        val digits = vital.fractionDigits
        val effect = plain.orEmpty().let { text -> text.indexOf(", lowers recovery").let { if (it < 0) "" else text.substring(it) } }
        return "${measured(value, vital)}, outside the usual ${number(low, digits)} to ${number(high, digits)}$effect"
    }

    private fun notes(journal: Set<JournalFactor>, effects: List<FactorEffect>): Map<String, String> = buildMap {
        put("journal", journal.map { it.words }.sorted().joinToString())
        effects.firstOrNull { it.factor in journal && abs(it.delta) >= 3 }?.let {
            val points = it.delta.rounded().toInt()
            val direction = if (points < 0) "lower" else "higher"
            val size = if (hidesScores) "" else "${abs(points)} points "
            put("journalEffect", "after ${it.factor.words} recovery was $size$direction on average, ${it.daysWith} days logged")
        }
    }

    private fun row(day: DaySummary): String {
        val slept = day.sleep?.takeIf { it.hasData }?.let { BriefEngine.duration(it.sleptMinutes).replace(" ", "") }
        return listOf(
            day.date.takeLast(5),
            day.recovery?.let { if (hidesScores) it.zone.word else it.score.toString() },
            day.record.hrv?.let { number(it, 0) },
            day.record.restingHR?.let { number(it, 0) },
            slept,
            if (hidesScores) day.balance.state.word else number(day.load.score, 0),
        ).joinToString(" ") { it ?: "-" }
    }

    /** Sleep has a fact of its own. */
    private fun vital(factor: RecoveryFactor): Vital? = when (factor) {
        RecoveryFactor.HRV -> Vital.HRV
        RecoveryFactor.RESTING_HR -> Vital.RESTING_HR
        RecoveryFactor.RESPIRATORY_RATE -> Vital.RESPIRATORY_RATE
        RecoveryFactor.SLEEP -> null
    }

    private fun measured(value: Double, vital: Vital): String =
        number(value, vital.fractionDigits) + (if (vital == Vital.SPO2) "" else " ") + vital.unit

    /** The name both platforms use in files. */
    private val Vital.key: String get() = Vital.serializer().descriptor.getElementName(ordinal)

    /** "low", "room" and so on, for a zone or a state. */
    private val Enum<*>.word: String get() = name.lowercase()

    companion object {
        /**
         * @param history earlier days, oldest first; the last six become rows, together with [day].
         * @param hidesScores for people who chose words instead of scores.
         */
        fun build(
            day: DaySummary,
            history: List<DaySummary> = emptyList(),
            journal: Set<JournalFactor> = emptySet(),
            effects: List<FactorEffect> = emptyList(),
            hidesScores: Boolean = false,
        ): DailyContext = DailyContextBuilder(hidesScores).build(day, history, journal, effects)

        /**
         * Rounds an exact half to the even neighbour, as iOS does when it prints a number.
         * `String.format` would turn an HRV of 58.5 into 59 here and 58 there.
         */
        internal fun number(value: Double, digits: Int): String =
            BigDecimal(value).setScale(digits, RoundingMode.HALF_EVEN).toPlainString()
    }
}
