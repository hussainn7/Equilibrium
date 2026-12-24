package com.hussainn7.equilibrium.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/**
 * Calendar days are identified by a "yyyy-MM-dd" string everywhere in the app.
 * Strings sort chronologically, survive JSON, and never drift with time zones.
 */
object DayKey {
    fun of(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        instant.atZone(zone).toLocalDate().toString()

    fun today(zone: ZoneId = ZoneId.systemDefault()): String = of(Instant.now(), zone)

    fun date(key: String): LocalDate? =
        try {
            LocalDate.parse(key)
        } catch (_: DateTimeParseException) {
            null
        }

    /** Local midnight at the start of the day. */
    fun startOfDay(key: String, zone: ZoneId = ZoneId.systemDefault()): Instant? =
        date(key)?.atStartOfDay(zone)?.toInstant()

    fun addDays(key: String, n: Int): String = date(key)?.plusDays(n.toLong())?.toString() ?: key

    /** Every day from [from] to [to], both included, oldest first. */
    fun keys(from: String, to: String): List<String> {
        val start = date(from) ?: return emptyList()
        val end = date(to) ?: return emptyList()
        return generateSequence(start) { it.plusDays(1) }.takeWhile { it <= end }.map { it.toString() }.toList()
    }

    /** The last [count] days ending at [endingAt], oldest first. */
    fun last(count: Int, endingAt: String): List<String> = keys(addDays(endingAt, -(count - 1)), endingAt)

    /** Whole days from [a] to [b]. */
    fun distance(a: String, b: String): Int? {
        val start = date(a) ?: return null
        val end = date(b) ?: return null
        return ChronoUnit.DAYS.between(start, end).toInt()
    }
}
