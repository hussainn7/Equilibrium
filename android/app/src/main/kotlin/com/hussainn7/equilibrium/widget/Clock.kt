package com.hussainn7.equilibrium.widget

import android.content.Context
import android.text.format.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Times and days, written the way the phone writes them. */
class Clock(
    val zone: ZoneId,
    private val time: DateTimeFormatter,
    private val weekdayAndTime: DateTimeFormatter,
    private val date: DateTimeFormatter,
    private val weekday: DateTimeFormatter,
) {
    /** "07:10" */
    fun time(instant: Instant): String = time.format(instant.atZone(zone))

    /** "Wed 21:32" */
    fun weekdayAndTime(instant: Instant): String = weekdayAndTime.format(instant.atZone(zone))

    /** "12 Dec" */
    fun date(instant: Instant): String = date.format(instant.atZone(zone))

    /** "Wed" */
    fun weekday(date: LocalDate): String = weekday.format(date)

    companion object {
        fun of(context: Context): Clock {
            val locale = Locale.getDefault()
            val hours = if (DateFormat.is24HourFormat(context)) "Hm" else "hm"
            fun formatter(skeleton: String) = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
            return Clock(ZoneId.systemDefault(), formatter(hours), formatter("EEE$hours"), formatter("dMMM"), formatter("EEE"))
        }
    }
}
