package com.hussainn7.equilibrium.ui.shell

import android.icu.text.DateIntervalFormat
import android.icu.util.DateInterval
import android.icu.util.ULocale
import android.text.format.DateFormat
import com.hussainn7.equilibrium.core.model.DayKey
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Days and times in the language and order of the phone. */
object DayLabel {
    /** "Today", "Yesterday" or "Thu 24 Dec". */
    fun short(key: String, today: String): String = when (key) {
        today -> "Today"
        DayKey.addDays(today, -1) -> "Yesterday"
        else -> dated(key)
    }

    fun dated(key: String): String = format(key, "EEEdMMM")

    fun weekday(key: String): String = format(key, "EEE")

    /** "24 Dec". */
    fun date(key: String): String = format(key, "dMMM")

    /** The phone's own order of day and month. */
    fun format(key: String, skeleton: String): String = DayKey.date(key)?.let { write(it, skeleton) } ?: key

    /** "3–9 Nov", both days included. */
    fun span(from: String, to: String): String {
        val start = DayKey.startOfDay(from) ?: return from
        val end = DayKey.startOfDay(to) ?: return from
        return writeSpan(DateInterval(start.toEpochMilli(), end.toEpochMilli()), Locale.getDefault())
    }

    /** "07:10" or "7:10 AM", as the phone is set. */
    fun time(instant: Instant): String = time(instant.atZone(ZoneId.systemDefault()).toLocalTime())

    fun time(time: LocalTime): String = write(time, if (is24Hour) "Hm" else "hm")

    /** Shorter, for an axis: "07:00" or "7 AM". */
    fun hour(time: LocalTime): String = write(time, if (is24Hour) "Hm" else "h")

    /** Set when the app comes to the front; reading it needs a context. */
    var is24Hour: Boolean = true

    /** The order and signs of a language for the parts of a date. Unit tests have no Android to ask. */
    internal var pattern: (Locale, skeleton: String) -> String = DateFormat::getBestDateTimePattern
    internal var writeSpan: (DateInterval, Locale) -> String = { span, locale ->
        DateIntervalFormat.getInstance("dMMM", ULocale.forLocale(locale)).format(span)
    }

    private val formats = ConcurrentHashMap<Pair<Locale, String>, DateTimeFormatter>()

    private fun write(time: TemporalAccessor, skeleton: String): String {
        val locale = Locale.getDefault()
        return formats.getOrPut(locale to skeleton) {
            DateTimeFormatter.ofPattern(pattern(locale, skeleton), locale)
        }.format(time)
    }
}
