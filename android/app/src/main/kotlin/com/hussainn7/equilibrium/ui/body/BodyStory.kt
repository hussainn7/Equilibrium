package com.hussainn7.equilibrium.ui.body

import androidx.compose.runtime.Immutable
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.Stats
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.JournalEntry
import com.hussainn7.equilibrium.core.model.Workout
import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.trends.TrendDay
import com.hussainn7.equilibrium.ui.trends.TrendHistory
import com.hussainn7.equilibrium.ui.trends.monthWord
import java.time.LocalDate
import kotlin.math.abs

/** Everything on Body, worked out once per change and away from the main thread. */
@Immutable
class BodyStory(
    history: TrendHistory, summaries: Map<String, DaySummary>, journal: Map<String, JournalEntry>, isWeekend: (LocalDate) -> Boolean,
) {
    /**
     * @param now the last 30 days.
     * @param then 30 days a few months back.
     */
    data class Row(val value: BodyValue, val now: Double, val then: Double?)

    data class Session(val day: String, val workout: Workout)

    /** @param leading what the headline is about, so it can be the first thing drawn. */
    data class Lead(val headline: String, val detail: String, val leading: BodyValue? = null)

    val rows: List<Row>

    /** "September", once there is something to look back on. */
    val thenName: String?

    init {
        // Today isn't finished, so its steps would pull the average down.
        val finished = history.days.dropLast(1)
        val past = past(finished)
        rows = BodyValue.entries.mapNotNull { value ->
            average(value, finished.takeLast(30), least = 3)?.let { now -> Row(value, now, past?.let { average(value, it, least = 10) }) }
        }
        thenName = past?.takeIf { rows.any { it.then != null } }?.let { monthWord(it[it.size / 2].day) }
    }

    val lead: Lead = lead(rows, thenName)

    private val isEarly = history.days.size < 35

    /** Averages of a week each, or single days while there are only a few weeks. */
    val points: List<TrendDay> = if (isEarly) history.last(30) else history.weeks
    val span: Int = if (isEarly) 1 else 7
    val hours: WeekHours? = WeekHours.of(history.days.takeLast(60), isWeekend)

    /** The last 90 days, newest first. */
    val sessions: List<Session> = summaries.values.filter { it.date in DayKey.addDays(history.today, -89)..history.today }
        .flatMap { day -> day.record.workouts.map { Session(day.date, it) } }.sortedByDescending { it.workout.start }
    val recentSessions: String = summary(sessions, since = DayKey.addDays(history.today, -29))

    /** Days with something noted, newest first. */
    val notes: List<JournalEntry> = journal.values.filter { !it.isNothing }.sortedByDescending { it.date }

    companion object {
        /**
         * The 30 days that began four months ago, or the first ones if there are fewer. Null
         * while they would come too close to the last 30.
         */
        internal fun past(days: List<TrendDay>): List<TrendDay>? = if (days.size < 70) null else days.takeLast(120).take(30)

        private fun average(value: BodyValue, days: List<TrendDay>, least: Int): Double? {
            val values = days.mapNotNull(value.value)
            // Fitness only gets a new value now and then.
            return if (values.size >= if (value == BodyValue.VO2_MAX) 1 else least) Stats.mean(values) else null
        }

        /** The biggest change first, the next one behind it. */
        internal fun lead(rows: List<Row>, month: String?): Lead {
            if (rows.isEmpty()) {
                return Lead("Nothing here yet", "This page shows what changes slowly: your heart at rest, fitness, and the hours you keep.")
            }
            if (month == null) return Lead("Your first weeks", "After about ten weeks, this page compares you with how you started.")
            val changes = rows.filter { weight(it) >= 1 }.sortedByDescending(::weight)
            val first = changes.firstOrNull() ?: return Lead("Much the same as in $month", "Nothing on this page has moved far since then.")
            // Distance follows steps, so it isn't news of its own.
            val next = changes.drop(1).firstOrNull { !(first.value.isAmount && it.value.isAmount) }
            return Lead(
                "${clause(first)} than in $month", sentence(first) + next?.let { " ${clause(it)}, ${numbers(it)}." }.orEmpty(), first.value,
            )
        }

        /** How large a change is, where 1 is the smallest worth a sentence. */
        private fun weight(row: Row): Double {
            val then = row.then?.takeIf { it > 0 } ?: return 0.0
            val change = abs(row.now - then)
            return when (row.value) {
                BodyValue.RESTING_HR -> change / 2
                BodyValue.HRV -> change / then / 0.08
                BodyValue.VO2_MAX -> change
                BodyValue.STEPS, BodyValue.DISTANCE -> change / then / 0.15
            }
        }

        private fun clause(row: Row): String {
            val isUp = row.now > (row.then ?: row.now)
            val direction = if (isUp) "higher" else "lower"
            return when (row.value) {
                BodyValue.RESTING_HR -> "Your resting heart rate is $direction"
                BodyValue.HRV -> "Your HRV is $direction"
                BodyValue.VO2_MAX -> "Your VO₂ max is $direction"
                BodyValue.STEPS, BodyValue.DISTANCE -> if (isUp) "You walk more" else "You walk less"
            }
        }

        private fun numbers(row: Row): String = "${row.then?.let(row.value::text).orEmpty()} then and ${row.value.text(row.now)} now"

        private fun sentence(row: Row): String = (if (row.value.isAmount) "On average " else "") + numbers(row) + "."

        /** "11 in the last 30 days, about 50 min each." */
        internal fun summary(sessions: List<Session>, since: String): String {
            val recent = sessions.filter { it.day >= since }
            if (recent.isEmpty()) return "None in the last 30 days."
            val length = Say.about(Stats.mean(recent.map { it.workout.durationMinutes }))
            return if (recent.size == 1) "One in the last 30 days, about $length." else "${recent.size} in the last 30 days, about $length each."
        }
    }
}
