package com.hussainn7.equilibrium.core.model

import java.time.Instant

fun minutesBetween(start: Instant, end: Instant): Double = secondsBetween(start, end) / 60

internal fun secondsBetween(start: Instant, end: Instant): Double =
    (end.epochSecond - start.epochSecond) + (end.nano - start.nano) / 1e9

internal fun Instant.shiftedBy(seconds: Double): Instant = plusNanos(Math.round(seconds * 1e9))

/** Rounds halves away from zero, like Swift. Kotlin's own `round` goes to the even neighbour. */
fun Double.rounded(): Double = if (this < 0) -Math.round(-this).toDouble() else Math.round(this).toDouble()

internal fun Double.rounded(places: Int): Double {
    val scale = Math.pow(10.0, places.toDouble())
    return (this * scale).rounded() / scale
}
