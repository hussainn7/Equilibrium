package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.runtime.Immutable
import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.rounded
import com.hussainn7.equilibrium.ui.shell.DayLabel
import java.time.DayOfWeek
import java.time.YearMonth
import kotlin.math.abs

/**
 * One month in the day picker.
 *
 * @param id "2026-12".
 * @param weeks seven places each; null before the first and after the last day of the month.
 */
@Immutable
class PickerMonth(val id: String, val title: String, val summary: String, val weeks: List<List<Day?>>) {
    /**
     * @param isAvailable has data, or is today.
     * @param level −1…1 inside that day's range, further out beyond it, null without a settled range.
     */
    class Day(val key: String, val number: Int, val isAvailable: Boolean, val level: Double?, val word: String)

    companion object {
        /** From the month of the first day with data to the current one, oldest first. */
        fun all(summaries: Map<String, DaySummary>, today: String, firstWeekday: DayOfWeek): List<PickerMonth> {
            val last = DayKey.date(today)?.let(YearMonth::from) ?: return emptyList()
            val first = summaries.keys.minOrNull()?.let(DayKey::date)?.let(YearMonth::from) ?: last
            return generateSequence(minOf(first, last)) { it.plusMonths(1) }.takeWhile { it <= last }
                .map { month(it, summaries, today, firstWeekday) }.toList()
        }

        private fun month(month: YearMonth, summaries: Map<String, DaySummary>, today: String, firstWeekday: DayOfWeek): PickerMonth {
            val days = (1..month.lengthOfMonth()).map { number ->
                val key = month.atDay(number).toString()
                val day = summaries[key]
                Day(key, number, isAvailable = day != null || key == today, day?.level, day?.rangeWord(isToday = key == today) ?: "No data")
            }
            val lead = Math.floorMod(month.atDay(1).dayOfWeek.value - firstWeekday.value, 7)
            val places = List(lead) { null } + days
            val first = days.first().key
            return PickerMonth(
                id = month.toString(),
                title = DayLabel.format(first, if (first.take(4) == today.take(4)) "LLLL" else "LLLLy"),
                summary = days.mapNotNull { summaries[it.key] }.rangeSummary(today),
                weeks = (places + List((7 - places.size % 7) % 7) { null }).chunked(7),
            )
        }

        /** Whole numbers, as the state compares them, so a load right at the edge sits where its word says. */
        private val DaySummary.level: Double?
            get() {
                if (balance.state == BalanceState.UNKNOWN || isLearning) return null
                val low = balance.targetLow.rounded()
                val half = (balance.targetHigh.rounded() - low) / 2
                return if (half > 0) (balance.load.rounded() - (low + half)) / half else null
            }
    }
}

/** What the position of a bubble on the band says, for the drawing: 0 is the middle, ±1 are its lines. */
internal fun bubbleOffset(level: Double, half: Float): Float {
    val beyond = (abs(level) - 1).coerceIn(0.0, 2.5)
    // Inside the band a bubble stays clear of the lines, outside it clearly crosses them.
    return if (abs(level) <= 1) (level * 1.5).toFloat() else (if (level > 0) 1 else -1) * (half + 4 + beyond * 1.6).toFloat()
}
