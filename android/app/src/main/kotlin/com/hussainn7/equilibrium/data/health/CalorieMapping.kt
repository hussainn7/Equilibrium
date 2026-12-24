package com.hussainn7.equilibrium.data.health

import kotlin.math.max

/**
 * Active calories from hourly totals. Fitbit shares only what was burned in all, rest
 * included. The quiet hours of a day show what rest costs, and the remainder is activity.
 * Null for a flat day: Health Connect invents an even resting burn where nothing was recorded.
 */
internal fun activeCalories(hourlyTotals: List<Double>): Double? {
    // Just after midnight there is nothing yet to compare with.
    if (hourlyTotals.size < 4) return null
    // Not the minimum, because the hour that is still running looks quieter than it was.
    val rest = hourlyTotals.sorted()[hourlyTotals.size / 4]
    return hourlyTotals.sumOf { max(0.0, it - rest) }.takeIf { it > 0 }
}
