package com.hussainn7.equilibrium.core.engine

/**
 * The short words next to a number. Kept here so that screens, widgets and both
 * platforms say the same thing.
 */
object Words {
    /** "within usual", under Recovery on Today. The usual is a range, not one number. */
    fun recovery(day: DaySummary, usual: ClosedFloatingPointRange<Double>?): String {
        val recovery = day.recovery ?: return "no night yet"
        return when {
            recovery.isCalibrating -> "first estimate"
            usual == null -> "out of 100"
            recovery.score > usual.endInclusive -> "above usual"
            recovery.score < usual.start -> "below usual"
            else -> "within usual"
        }
    }

    /** "all you needed", under Sleep. */
    fun sleep(slept: Double?, need: Double?): String {
        if (slept == null || need == null) return "not recorded"
        val short = need - slept
        return if (short < 20) "all you needed" else if (short < 60) "a little short" else "less than needed"
    }

    /** "past your range", under Load. */
    fun load(balance: BalanceResult, isToday: Boolean): String = when (balance.state) {
        BalanceState.OVER -> "past your range"
        BalanceState.BALANCED -> "in your range"
        BalanceState.ROOM, BalanceState.UNKNOWN -> when {
            isToday -> "so far"
            balance.isAboveTypical -> "above usual"
            else -> "below usual"
        }
    }

    /** One word per day in a week. */
    fun day(state: BalanceState, isToday: Boolean): String = when (state) {
        BalanceState.OVER -> "Over"
        BalanceState.BALANCED -> "In range"
        BalanceState.ROOM -> if (isToday) "So far" else "Under"
        BalanceState.UNKNOWN -> if (isToday) "So far" else "No night"
    }

    /** "All five usual", next to Vitals. */
    fun vitals(vitals: List<VitalReading>): String {
        val measured = vitals.filter { it.value != null }
        if (measured.isEmpty()) return "None last night"
        val known = measured.filter { it.state != VitalState.CALIBRATING }
        if (known.isEmpty()) return "Learning your usual"
        val out = known.filter { it.state.isOutOfRange }
        return when (out.size) {
            0 -> if (known.size == 1) "${known[0].vital.shortLabel} as usual" else "All ${number(known.size)} usual"
            1 -> "${out[0].vital.shortLabel} ${if (out[0].state == VitalState.HIGH) "above" else "below"} usual"
            else -> "${number(out.size).replaceFirstChar(Char::uppercaseChar)} outside usual"
        }
    }

    /** "Over on 3 of 6 days". Today only counts once it is over. */
    fun week(days: List<DaySummary>, today: String): String {
        val counted = days.filter {
            it.balance.state != BalanceState.UNKNOWN && (it.date != today || it.balance.state == BalanceState.OVER)
        }
        if (counted.isEmpty()) return ""
        val over = counted.count { it.balance.state == BalanceState.OVER }
        return if (over == 0) "Never over your range" else "Over on $over of ${counted.size} day${if (counted.size == 1) "" else "s"}"
    }

    private val numbers = listOf("no", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine")

    fun number(n: Int): String = numbers.getOrElse(n) { "$n" }
}
