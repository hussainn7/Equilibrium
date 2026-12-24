package com.hussainn7.equilibrium.ui.today.night

import androidx.compose.runtime.Immutable
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.SleepSession
import com.hussainn7.equilibrium.core.model.SleepStage
import com.hussainn7.equilibrium.ui.charts.ClockHours
import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.charts.Usual
import com.hussainn7.equilibrium.ui.charts.UsualHours
import com.hussainn7.equilibrium.ui.charts.clockHours
import com.hussainn7.equilibrium.ui.charts.slept
import com.hussainn7.equilibrium.ui.design.shownStages
import kotlin.math.abs

/**
 * Everything the Sleep screen says and shows about one night, worked out once.
 *
 * @param history the 30 days before, oldest first.
 * @param isToday false when looking back.
 */
@Immutable
class SleepStory(key: String, day: DaySummary?, history: List<DaySummary>, isToday: Boolean) {
    data class Stage(val stage: SleepStage, val minutes: Double, val usual: Usual?) {
        val range: ClosedFloatingPointRange<Double>? get() = usual?.range?.let { atLeast(10.0, it) }
    }

    private val sleep = day?.sleep?.takeIf { it.hasData }
    private val record = day?.record?.takeIf { sleep != null }
    private val past = history.filter { it.slept != null }

    val slept: Double? = sleep?.sleptMinutes
    val need: Double? = sleep?.needMinutes
    val usualSleep: Usual? = Usual.of(past.mapNotNull { it.slept })
    val session: SleepSession? = record?.mainSleep
    val naps: List<SleepSession> = record?.naps.orEmpty().sortedBy { it.start }

    /** Deepest first. Empty when the band only knew "asleep". */
    val stages: List<Stage> = stages(sleep?.stageMinutes.orEmpty(), past.mapNotNull { it.sleep?.stageMinutes })

    val hours: ClockHours? = day?.clockHours
    val usualHours: UsualHours? = UsualHours.of(past.mapNotNull { it.clockHours })
    val hoursNote: String? = hours?.let { now -> usualHours?.let { compare(now, it) } }

    /** The two weeks up to this night. */
    val nights: List<Pair<String, ClockHours?>> = (history + listOfNotNull(day)).associateBy { it.date }.let { byDay ->
        DayKey.last(14, key).map { it to byDay[it]?.clockHours }
    }

    val owed: Double = day?.sleep?.debtMinutes ?: 0.0
    val nextNeed: Double? = day?.sleep?.nextNeedMinutes

    val verdict: String = verdict(slept, need)
    val reason: String = reason(slept, need, hours, usualHours, usualSleep, isToday)

    companion object {
        private fun isStaged(minutes: Map<SleepStage, Double>) = (minutes[SleepStage.DEEP] ?: 0.0) + (minutes[SleepStage.REM] ?: 0.0) > 0

        private fun stages(night: Map<SleepStage, Double>, past: List<Map<SleepStage, Double>>): List<Stage> {
            if (!isStaged(night)) return emptyList()
            val staged = past.filter(::isStaged)
            return shownStages.reversed().map { stage ->
                Stage(stage, night[stage] ?: 0.0, Usual.of(staged.map { it[stage] ?: 0.0 }))
            }
        }

        /** Same limits as `Words.sleep`, so Today and this screen never disagree. */
        fun verdict(slept: Double?, need: Double?): String {
            if (slept == null || need == null) return "No sleep recorded"
            val short = need - slept
            return if (short < 20) "You slept enough" else if (short < 60) "A little short" else "A short night"
        }

        fun reason(
            slept: Double?, need: Double?, hours: ClockHours?, usual: UsualHours?, usualSleep: Usual?, isToday: Boolean,
        ): String {
            if (slept == null || need == null) {
                return if (isToday) "Last night shows up here once your band has synced." else "Your band didn’t record this night."
            }
            if (need - slept < 20) {
                val range = usualSleep?.range ?: return "All the sleep you needed."
                return when {
                    slept > range.endInclusive -> "Longer than most of your nights."
                    slept < range.start -> "Shorter than most of your nights, and still enough."
                    else -> "About as long as most of your nights."
                }
            }
            val short = "${Say.duration(need - slept)} less than you needed."
            if (hours == null || usual == null) return short
            val later = hours.bed - usual.averageBed
            val earlier = usual.averageWake - hours.wake
            return when {
                hours.bed > usual.bed.endInclusive && later >= 20 -> "$short You went to bed ${Say.about(later)} later than usual."
                hours.wake < usual.wake.start && earlier >= 20 -> "$short You got up ${Say.about(earlier)} earlier than usual."
                else -> short
            }
        }

        /** Bed and wake time against your usual hours, in one sentence. */
        fun compare(now: ClockHours, usual: UsualHours): String {
            // Null inside the usual range, otherwise minutes later, or earlier when below
            // zero. A few minutes past the edge are not worth a sentence.
            fun shift(value: Double, range: ClosedFloatingPointRange<Double>, average: Double): Double? =
                (value - average).takeUnless { value in range.start - 10..range.endInclusive + 10 }

            fun words(shift: Double) = "${Say.about(abs(shift))} ${if (shift > 0) "later" else "earlier"} than usual"
            val bed = shift(now.bed, usual.bed, usual.averageBed)
            val wake = shift(now.wake, usual.wake, usual.averageWake)
            return when {
                bed == null && wake == null -> "Both inside your usual hours."
                wake == null -> "You went to bed ${words(bed!!)} and got up at your usual time."
                bed == null -> "You went to bed at your usual time and got up ${words(wake)}."
                bed > 0 == wake > 0 -> "You went to bed ${Say.about(abs(bed))} and got up ${words(wake)}."
                else -> "You went to bed ${words(bed)} and got up ${words(wake)}."
            }
        }

        /** Keeps a very steady history from turning into a range nobody can hit. */
        fun atLeast(width: Double, range: ClosedFloatingPointRange<Double>): ClosedFloatingPointRange<Double> {
            val missing = width - (range.endInclusive - range.start)
            return if (missing <= 0) range else range.start - missing / 2..range.endInclusive + missing / 2
        }
    }
}
