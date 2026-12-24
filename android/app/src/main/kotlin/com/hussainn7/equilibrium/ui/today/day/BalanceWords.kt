package com.hussainn7.equilibrium.ui.today.day

import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.LoadTrend
import com.hussainn7.equilibrium.core.engine.Zone
import com.hussainn7.equilibrium.ui.charts.Say

/** The sentences on the Balance screen. */
class BalanceWords(private val day: DaySummary, private val isToday: Boolean, private val isEvening: Boolean, private val showsNumbers: Boolean) {
    private val balance = day.balance
    private val range = if (isToday) "today’s range" else "that day’s range"

    val verdict: String
        get() {
            val recovery = day.recovery
                ?: return if (!isToday) "No range that day" else if (isEvening) "No range today" else "No range yet today"
            if (recovery.isCalibrating) return "Learning your usual"
            return when (balance.state) {
                BalanceState.OVER -> "Past $range"
                BalanceState.BALANCED -> "Inside $range"
                BalanceState.ROOM, BalanceState.UNKNOWN -> when {
                    isToday && !isEvening -> "Room for more today"
                    balance.isAboveTypical -> "Just short of $range"
                    else -> "An easy day"
                }
            }
        }

    /** Why the range sits where it does. */
    val reason: String
        get() {
            val recovery = day.recovery ?: return "The range comes from your recovery, and that needs a night with your band on."
            if (recovery.isCalibrating) return "The range is a first estimate. It gets personal after a few more nights."
            val typical = balance.typicalLoad
                ?: return "${recovered(recovery.zone)}. There are too few days yet to know a typical one for you."
            val place = if (typical < balance.targetLow) "above" else if (typical > balance.targetHigh) "below" else "around"
            return "${recovered(recovery.zone)}, so $range ${if (isToday) "sits" else "sat"} $place a typical day."
        }

    private fun recovered(zone: Zone): String = when (zone) {
        Zone.HIGH -> "You recovered well"
        Zone.MEDIUM -> "You recovered fairly well"
        Zone.LOW -> "Your recovery was low"
    }

    /**
     * The last week against the last month.
     *
     * @param ratio 1 is the same as usual.
     */
    data class Trend(val title: String, val sentence: String, val ratio: Double)

    val trend: Trend?
        get() {
            val ratio = balance.weekRatio ?: return null
            val month = balance.typicalLoad ?: return null
            val (title, sentence) = when (balance.trend ?: return null) {
                LoadTrend.EASING -> "A lighter week than usual" to "You have done less than in your last four weeks."
                LoadTrend.STEADY -> "A steady week" to "It is much like your last four weeks."
                LoadTrend.BUILDING -> "A harder week than usual" to "You are adding load, step by step."
                LoadTrend.SPIKING -> "Much more than usual" to "Your body is used to less. A few easier days let it catch up."
            }
            val averages = "Your load averaged ${Say.whole(ratio * month)} over the 7 days before ${if (isToday) "today" else "this one"}, " +
                "and ${Say.whole(month)} over 28 days."
            return Trend(title, if (showsNumbers) "$sentence $averages" else sentence, ratio)
        }

    /** How this is worked out, in paragraphs. */
    val method: List<String>
        get() = buildList {
            add(
                "Load adds up every minute your heart worked. A minute counts more the closer your heart rate comes to its maximum, " +
                    "and every further point is harder to earn than the last.",
            )
            add(
                "The range starts from your average load over the last 28 days, rest days included. Good recovery moves it up, " +
                    "low recovery moves it down." + if (showsNumbers) " It reaches 9 points to either side." else "",
            )
            val recovery = day.recovery
            if (recovery != null && showsNumbers) {
                val start = balance.typicalLoad?.let { "an average load of ${Say.whole(it)}" }
                    ?: "a starting value of 40, until there are five earlier days,"
                val middle = Say.whole((balance.targetLow + balance.targetHigh) / 2)
                add("${if (isToday) "Today" else "That day"}: $start and a recovery of ${recovery.score} put the middle at $middle.")
            }
            if (day.load.isEstimate) add("There was no minute-by-minute heart rate, so this load is estimated from workouts and steps.")
        }
}
