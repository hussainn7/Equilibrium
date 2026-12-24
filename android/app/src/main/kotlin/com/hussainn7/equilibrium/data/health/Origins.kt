package com.hussainn7.equilibrium.data.health

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** The Google Health app, which kept Fitbit's package name. */
const val FITBIT = "com.fitbit.FitbitMobile"

/** What the band recorded, or everything there is when the band recorded nothing. */
internal fun <T> List<T>.preferFitbit(origin: (T) -> String): List<T> =
    filter { origin(it) == FITBIT }.ifEmpty { this }

/** Two apps may have recorded the same thing. Of any that overlap, the earliest in this list stays. */
internal fun <T> List<T>.withoutOverlaps(start: (T) -> Instant, end: (T) -> Instant): List<T> {
    val kept = mutableListOf<T>()
    for (candidate in this) {
        if (kept.none { start(it) < end(candidate) && start(candidate) < end(it) }) kept += candidate
    }
    return kept
}

/** The calendar day where the person was at the time, which may not be the phone's zone today. */
internal fun dayOf(time: Instant, offset: ZoneOffset?, zone: ZoneId): String =
    time.atZone(offset ?: zone).toLocalDate().toString()
