package com.hussainn7.equilibrium.core.engine

import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import java.time.ZoneId

data class AnalysisConfig(val load: LoadConfig = LoadConfig(), val sleep: SleepConfig = SleepConfig())

/** Everything the app shows about one day. */
data class DaySummary(
    val date: String,
    val record: DayRecord,
    val recovery: RecoveryResult?,
    val sleep: SleepResult?,
    val load: LoadResult,
    val balance: BalanceResult,
    val vitals: List<VitalReading>,
    /** Vitals worth a heads-up. */
    val flagged: List<Vital>,
) {
    /** True once last night has arrived. */
    val hasNight: Boolean get() = recovery != null || sleep?.hasData == true

    fun vital(vital: Vital): VitalReading? = vitals.firstOrNull { it.vital == vital }
}

/**
 * Turns raw days into scores. Pure: the same input always gives the same output,
 * on iOS and on Android.
 */
object Analyzer {
    private const val HISTORY_DAYS = 60

    fun run(
        days: Map<String, DayRecord>,
        config: AnalysisConfig = AnalysisConfig(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Map<String, DaySummary> {
        val sleep = SleepEngine.analyze(days, config.sleep, zone)
        val keys = days.keys.sorted()
        val records = keys.map(days::getValue)
        val loads = records.map { LoadEngine.day(it, config.load) }
        val scores = loads.map { it.score }
        val result = LinkedHashMap<String, DaySummary>()
        var yesterday = emptyList<VitalReading>()

        for ((index, key) in keys.withIndex()) {
            val record = records[index].run {
                copy(workouts = workouts.map { it.copy(load = LoadEngine.workout(it, this, config.load)) })
            }
            val history = records.subList((index - HISTORY_DAYS).coerceAtLeast(0), index)
            val night = sleep[key]
            val recovery = RecoveryEngine.compute(record, history, night?.takeIf { it.hasData }?.score)
            val load = loads[index]
            val vitals = VitalsEngine.evaluate(record, history)
            val previousIsYesterday = index > 0 && keys[index - 1] == DayKey.addDays(key, -1)

            result[key] = DaySummary(
                date = key,
                record = record,
                recovery = recovery,
                sleep = night,
                load = load,
                balance = BalanceEngine.compute(recovery?.score, load.score, scores.subList(0, index)),
                vitals = vitals,
                flagged = VitalsEngine.flagged(vitals, if (previousIsYesterday) yesterday else emptyList()),
            )
            yesterday = vitals
        }
        return result
    }
}
