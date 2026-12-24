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
object DailyContextBuilder {
    /** @param history earlier days, oldest first; the last six become rows, together with [day]. */
    fun build(
        day: DaySummary,
        history: List<DaySummary> = emptyList(),
        journal: Set<JournalFactor> = emptySet(),
        effects: List<FactorEffect> = emptyList(),
    ): DailyContext {
        val facts = LinkedHashMap<String, String>()
        day.recovery?.let { facts += recovery(it, yesterday = history.lastOrNull()?.recovery?.score) }
        day.sleep?.takeIf { it.hasData }?.let { facts += sleep(it) }
        if (day.balance.state != BalanceState.UNKNOWN) facts += load(day.balance)
        for (vital in day.flagged) {
            val text = unusual(day, vital, plain = facts[vital.key]) ?: continue
            // Replaces the plain line, and moves to the end with the other unusual ones.
            facts -= vital.key
            facts[vital.key] = text
        }
        if (journal.isNotEmpty()) facts += notes(journal, effects)
        return DailyContext(day.date, facts.map { Fact(it.key, it.value) }, (history.takeLast(6) + day).map(::row))
    }

    private fun recovery(result: RecoveryResult, yesterday: Int?): Map<String, String> = buildMap {
        put(
            "recovery",
            buildString {
                append("${result.score} of 100, ${result.zone.name.lowercase()}")
                if (yesterday != null) append(", yesterday $yesterday")
                if (result.isCalibrating) append(", still learning what is normal, ${result.nightsOfData} nights so far")
            },
        )
        if (!result.isCalibrating) {
            for ((component, points) in RecoveryExplainer.points(result)) {
                val normal = component.normal ?: continue
                val vital = vital(component.factor) ?: continue
                val digits = vital.fractionDigits
                val effect = points.rounded().toInt()
                val change = when {
                    effect <= -2 -> ", lowers recovery by ${-effect} points"
                    effect >= 2 -> ", raises recovery by $effect points"
                    else -> ""
                }
                put(vital.key, "${number(component.value, digits)} ${vital.unit}, normal ${number(normal, digits)} ${vital.unit}$change")
            }
        }
        val extra = RecoveryExplainer.extraLoss(result)
        if (extra > 0) put("otherVitals", "blood oxygen or skin temperature lowers recovery by $extra points")
    }

    private fun sleep(night: SleepResult): Map<String, String> = buildMap {
        val slept = BriefEngine.duration(night.sleptMinutes)
        put("sleep", "$slept of ${BriefEngine.duration(night.needMinutes)} needed, ${number(night.score, 0)} %")
        if (night.debtMinutes >= 60) put("sleepDebt", BriefEngine.duration(night.debtMinutes))
        night.consistency?.takeIf { it < 60 }?.let { put("bedtime", "less regular than usual, ${number(it, 0)} of 100") }
    }

    private fun load(balance: BalanceResult): Map<String, String> = buildMap {
        val range = "${number(balance.targetLow, 0)} to ${number(balance.targetHigh, 0)}"
        put("load", "${number(balance.load, 0)} so far, range for today $range, state ${balance.state.name.lowercase()}")
        balance.weekRatio?.takeIf { it > 1.15 }?.let {
            put("loadTrend", "last 7 days ${((it - 1) * 100).rounded().toInt()} % above the last 28 days")
        }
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
        return "${number(value, digits)} ${vital.unit}, outside the usual ${number(low, digits)} to ${number(high, digits)}$effect"
    }

    private fun notes(journal: Set<JournalFactor>, effects: List<FactorEffect>): Map<String, String> = buildMap {
        put("journal", journal.map { it.words }.sorted().joinToString())
        effects.firstOrNull { it.factor in journal && abs(it.delta) >= 3 }?.let {
            val points = it.delta.rounded().toInt()
            val direction = if (points < 0) "lower" else "higher"
            put(
                "journalEffect",
                "after ${it.factor.words} recovery was ${abs(points)} points $direction on average, ${it.daysWith} days logged",
            )
        }
    }

    private fun row(day: DaySummary): String {
        val slept = day.sleep?.takeIf { it.hasData }?.let { BriefEngine.duration(it.sleptMinutes).replace(" ", "") }
        return listOf(
            day.date.takeLast(5),
            day.recovery?.score?.toString(),
            day.record.hrv?.let { number(it, 0) },
            day.record.restingHR?.let { number(it, 0) },
            slept,
            number(day.load.score, 0),
        ).joinToString(" ") { it ?: "-" }
    }

    /** Sleep has a fact of its own. */
    private fun vital(factor: RecoveryFactor): Vital? = when (factor) {
        RecoveryFactor.HRV -> Vital.HRV
        RecoveryFactor.RESTING_HR -> Vital.RESTING_HR
        RecoveryFactor.RESPIRATORY_RATE -> Vital.RESPIRATORY_RATE
        RecoveryFactor.SLEEP -> null
    }

    /** The name both platforms use in files. */
    private val Vital.key: String get() = Vital.serializer().descriptor.getElementName(ordinal)

    /**
     * Rounds an exact half to the even neighbour, as iOS does when it prints a number.
     * `String.format` would turn an HRV of 58.5 into 59 here and 58 there.
     */
    internal fun number(value: Double, digits: Int): String =
        BigDecimal(value).setScale(digits, RoundingMode.HALF_EVEN).toPlainString()
}
