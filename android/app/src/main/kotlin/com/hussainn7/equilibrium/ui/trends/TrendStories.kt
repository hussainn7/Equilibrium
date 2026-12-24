package com.hussainn7.equilibrium.ui.trends

import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.engine.Stats
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.ui.charts.ClockHours
import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.shell.DayLabel
import kotlin.math.abs
import kotlin.math.max

/** The sentence a trend leads with, and what backs it up. */
data class TrendStory(val headline: String, val detail: String? = null)

/** Every sentence on Trends. Pure, so each can be checked with a handful of numbers. */
object TrendStories {
    fun story(metric: TrendMetric, period: TrendPeriod, history: TrendHistory, showsScores: Boolean): TrendStory = when (metric) {
        TrendMetric.BALANCE -> balance(period, history, showsScores)
        TrendMetric.RECOVERY -> recovery(period, history, showsScores)
        TrendMetric.LOAD -> load(period, history, showsScores)
        TrendMetric.SLEEP -> sleep(period, history)
        TrendMetric.HEART_RATE -> heartRate(period, history)
    }

    // Balance

    fun balance(period: TrendPeriod, history: TrendHistory, showsScores: Boolean): TrendStory {
        // Today only counts once it is over the range; until then it isn't finished.
        val counted = history.last(period.length).filter {
            it.state != null && (it.day != history.today || it.isOver)
        }
        if (counted.isEmpty()) return TrendStory("No ranges yet", "A day gets its range once the app knows what is usual for you.")
        val over = counted.count { it.isOver }
        val inside = counted.count { it.state == BalanceState.BALANCED }
        val below = counted.size - over - inside
        val headline: String
        val rest: String?
        if (over > 0) {
            headline = "Over range on $over of ${days(counted.size)}"
            val others = listOfNotNull("inside it on $inside".takeIf { inside > 0 }, "below it on $below".takeIf { below > 0 })
            rest = if (others.isEmpty()) null else others.joinToString(", ").replaceFirstChar(Char::uppercaseChar) + "."
        } else if (inside * 2 >= counted.size) {
            headline = "In range on $inside of ${days(counted.size)}"
            rest = if (below > 0) "Below it on the other${if (below == 1) "" else " $below"}." else null
        } else {
            headline = "Never over your range"
            rest = when {
                inside > 0 -> "Below it on ${days(below)}, inside it on $inside."
                counted.size == 1 -> "Below it on the one day so far."
                else -> "Below it on all ${counted.size} days so far."
            }
        }
        return TrendStory(headline, afterOver(period, history, showsScores) ?: rest)
    }

    /** Recovery on the mornings after days over the range, against all other mornings. */
    private fun afterOver(period: TrendPeriod, history: TrendHistory, showsScores: Boolean): String? {
        fun groups(length: Int): GroupPair? {
            val (over, others) = history.last(length).zipWithNext()
                .filter { (day, next) -> day.state != null && next.recovery != null }
                .partition { (day, _) -> day.isOver }
            return GroupPair.of(over.map { it.second.recovery!! }, others.map { it.second.recovery!! }, least = 3)
        }
        groups(period.length)?.let { pair ->
            val after = pair.average
            val other = pair.otherAverage
            if (abs(pair.difference) < 3) {
                return if (showsScores) {
                    "The mornings after made no difference: recovery averaged ${Say.whole(Stats.mean(pair.first + pair.second))}."
                } else {
                    "The mornings after made no difference to your recovery."
                }
            }
            return if (showsScores) {
                "After those days your recovery averaged ${Say.whole(after)}. After the others it averaged ${Say.whole(other)}."
            } else {
                "After those days your recovery was ${if (after < other) "lower" else "higher"} than after the others."
            }
        }
        // One week rarely has enough of both, so look further back and say so.
        val pair = (if (period == TrendPeriod.WEEK) groups(60) else null)?.takeIf { abs(it.difference) >= 3 } ?: return null
        val since = if (history.days.size >= 60) "Over the last two months" else "So far"
        return if (showsScores) {
            "$since, recovery averaged ${Say.whole(pair.average)} after days over your range and ${Say.whole(pair.otherAverage)} after the others."
        } else {
            "$since, your recovery was ${if (pair.difference < 0) "lower" else "higher"} after days over your range."
        }
    }

    // Recovery

    fun recovery(period: TrendPeriod, history: TrendHistory, showsScores: Boolean): TrendStory {
        val change = Change.of(period, history) { it.recovery }
        if (change == null) {
            if (history.days.all { it.recovery == null } && history.days.any { it.slept != null }) {
                return TrendStory("Learning your usual", "Recovery needs a few more nights to compare with.")
            }
            return tooEarly(history.last(period.length).mapNotNull { it.recovery }, "Recovery", showsScores, Say::whole)
        }
        val headline = direction("Recovery", change.difference, least = 4.0, period)
        if (!showsScores) return TrendStory(headline, "Compared with ${change.beforeWords}.")
        val now = Say.whole(change.now)
        val before = Say.whole(change.before)
        val detail = if (now == before) "It averaged $now, as in ${change.beforeWords}." else "It averaged $now. In ${change.beforeWords}, it was $before."
        val low = if (period == TrendPeriod.YEAR) lowestWeekday(history.days) { it.recovery } else null
        return TrendStory(headline, detail + low?.let { (name, average) -> " ${name}s are lowest, ${Say.whole(average)} on average." }.orEmpty())
    }

    // Load

    fun load(period: TrendPeriod, history: TrendHistory, showsScores: Boolean): TrendStory {
        fun aDay(value: Double) = "${Say.whole(value)} a day"
        // Today isn't finished, so it would pull every average down.
        val finished = history.last(period.length).filter { it.day != history.today && it.load != null }
        val loads = finished.mapNotNull { it.load }
        if (loads.size < 4) return tooEarly(loads, "Load", showsScores, ::aDay)
        val now = Stats.mean(loads)
        val hardest = finished.maxBy { it.load!! }.let { "${on(it.day, period)}, at ${Say.whole(it.load!!)}." }
        if (period == TrendPeriod.YEAR) {
            val easy = loads.count { it < now / 2 } * 100.0 / loads.size
            return TrendStory(
                if (showsScores) "Load averages ${aDay(now)}" else "Your load over the year",
                listOfNotNull(
                    "${Say.whole(easy)} % of your days were easy, with less than half of that.".takeIf { easy >= 1 },
                    "The hardest was $hardest".takeIf { showsScores },
                ).joinToString(" ").ifEmpty { null },
            )
        }
        val isWeek = period == TrendPeriod.WEEK
        val past = history.before(period.length, if (isWeek) 28 else 30).mapNotNull { it.load }
        if (past.size < 14) return tooEarly(loads, "Load", showsScores, ::aDay)
        val before = Stats.mean(past)
        val ratio = if (before > 1) now / before else 1.0
        val stretch = if (isWeek) "week" else "month"
        val headline = if (ratio >= 1.15) "A harder $stretch than usual" else if (ratio <= 0.85) "An easier $stretch than usual" else "A usual $stretch"
        val stretchBefore = if (isWeek) "four weeks" else "30 days"
        if (!showsScores) return TrendStory(headline, "Compared with the $stretchBefore before.")
        return TrendStory(
            headline, "Load averaged ${aDay(now)}, after ${Say.whole(before)} in the $stretchBefore before. The hardest day was $hardest",
        )
    }

    // Sleep

    fun sleep(period: TrendPeriod, history: TrendHistory): TrendStory {
        val nights = history.last(period.length).mapNotNull { day -> day.slept?.let { slept -> day.need?.let { slept to it } } }
        if (nights.isEmpty()) return TrendStory("No nights yet", "Your sleep shows up here after the first night with your band.")
        nights.singleOrNull()?.let { (slept, need) ->
            return TrendStory("One night so far", "You slept ${Say.duration(slept)} and needed ${Say.duration(need)}.")
        }
        // Same limit as "all you needed" on Today.
        val enough = nights.count { (slept, need) -> need - slept < 20 }
        val short = Stats.mean(nights.map { (slept, need) -> need - slept })
        return TrendStory(
            "Enough sleep on $enough of ${nights.size} nights",
            "${Say.duration(Stats.mean(nights.map { it.first }))} on average, " +
                if (short >= 5) "${Say.about(short)} short of what you needed." else "which is what you needed.",
        )
    }

    /** How much bedtime moves around, for the chart of bed and wake times. */
    fun regularity(hours: List<ClockHours>): String? {
        if (hours.size < 5) return null
        val spread = Stats.standardDeviation(hours.map { it.bed })
        return if (spread < 25) "You went to bed at much the same time." else "Your bedtime moved by about ${Say.about(spread)} either way."
    }

    // Heart rate

    fun heartRate(period: TrendPeriod, history: TrendHistory): TrendStory {
        val resting = Change.of(period, history) { it.restingHR } ?: return tooEarly(
            history.last(period.length).mapNotNull { it.restingHR }, "Resting heart rate", showsValue = true,
        ) { "${Say.whole(it)} bpm" }
        val now = Say.whole(resting.now)
        val before = Say.whole(resting.before)
        val hrv = Change.of(period, history) { it.hrv }?.let { Say.whole(it.before) to Say.whole(it.now) }
        val detail = "$now bpm on average, " +
            (if (now == before) "the same as in ${resting.beforeWords}." else "after $before in ${resting.beforeWords}.") +
            hrv?.let { (then, now) -> if (now == then) " HRV stayed at $now ms." else " HRV went from $then to $now ms." }.orEmpty()
        return TrendStory(direction("Resting heart rate", resting.difference, least = 1.5, period), detail)
    }

    // Two values together

    // The one that comes first in time leads: a day's load, then the night, then the morning.
    private val inTime = listOf(TrendMeasure.LOAD, TrendMeasure.SLEEP, TrendMeasure.RECOVERY, TrendMeasure.HRV, TrendMeasure.RESTING_HR)

    /**
     * Whether days with more of one value came with a different other value. The days are
     * split into the highest third and the rest, which anyone can picture.
     */
    fun link(a: TrendMeasure, b: TrendMeasure, period: TrendPeriod, history: TrendHistory, showsScores: Boolean): String {
        val (lead, follow) = listOf(a, b).sortedBy(inTime::indexOf)
        val window = history.last(max(period.length, 30))
        val pairs = window.zip(window.drop(if (lead == TrendMeasure.LOAD) 1 else 0)).mapNotNull { (first, second) ->
            lead.value(first)?.let { x -> follow.value(second)?.let { x to it } }
        }.sortedByDescending { it.first }
        val top = pairs.size / 3
        val stretch = if (period == TrendPeriod.YEAR) "the last year" else "the last 30 days"
        val split = GroupPair.of(pairs.take(top).map { it.second }, pairs.drop(top).map { it.second }, least = 5)
            ?: return "A few more days are needed to compare ${lead.word} with ${follow.word}."
        // With equal values there is no highest third.
        if (!split.isClear || pairs[top - 1].first <= pairs.last().first) {
            return "No clear link between ${lead.word} and ${follow.word} in $stretch."
        }
        val group = if (lead == TrendMeasure.LOAD) "after your $top hardest days" else "after your $top longest nights"
        val first = split.average
        val others = split.otherAverage
        return when {
            follow.isScore && !showsScores ->
                "In $stretch, ${follow.word} was ${if (first < others) "lower" else "higher"} $group than after the others."
            follow == TrendMeasure.SLEEP ->
                "In $stretch, you slept ${Say.duration(first)} $group and ${Say.duration(others)} after the others."
            else -> "In $stretch, ${follow.word} averaged ${follow.text(first)} $group and ${follow.text(others)} after the others."
        }
    }

    // Pieces

    private fun direction(name: String, difference: Double, least: Double, period: TrendPeriod): String {
        if (abs(difference) < least) return "$name is steady"
        val since = when (period) {
            TrendPeriod.WEEK -> "this week"
            TrendPeriod.MONTH -> "this month"
            TrendPeriod.YEAR -> "lately"
        }
        return "$name is ${if (difference > 0) "up" else "down"} $since"
    }

    private fun tooEarly(values: List<Double>, name: String, showsValue: Boolean, text: (Double) -> String): TrendStory {
        if (values.isEmpty()) return TrendStory("Nothing to show yet", "$name shows up here after the first days with your band.")
        return TrendStory(
            if (showsValue) "$name averages ${text(Stats.mean(values))}" else name, "There’s nothing to compare it with yet.",
        )
    }

    /** The weekday with the lowest average, if it stands out over at least eight weeks. */
    fun lowestWeekday(days: List<TrendDay>, value: (TrendDay) -> Double?): Pair<String, Double>? {
        val groups = days.mapNotNull { day -> value(day)?.let { v -> DayKey.date(day.day)?.let { it.dayOfWeek to v } } }
            .groupBy({ it.first }, { it.second })
        if (groups.size < 7) return null
        val (weekday, low) = groups.minBy { Stats.mean(it.value) }
        val pair = GroupPair.of(low, (groups - weekday).values.flatten(), least = 8) ?: return null
        return if (pair.isClear && pair.difference <= -6) weekday.word to pair.average else null
    }

    /** "Saturday" within a week, "19 Dec" further back. */
    private fun on(day: String, period: TrendPeriod): String =
        if (period == TrendPeriod.WEEK) DayKey.date(day)?.dayOfWeek?.word ?: day else DayLabel.date(day).replace(' ', ' ')

    private fun days(count: Int): String = "$count day${if (count == 1) "" else "s"}"
}
