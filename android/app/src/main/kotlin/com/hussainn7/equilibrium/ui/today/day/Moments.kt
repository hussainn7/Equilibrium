package com.hussainn7.equilibrium.ui.today.day

import com.hussainn7.equilibrium.core.engine.BriefEngine
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.Workout
import com.hussainn7.equilibrium.ui.shell.DayLabel
import java.time.Instant
import java.time.LocalTime

/** "07:10", or with the day in front when it was not today. */
internal fun moment(time: Instant, today: String): String {
    val key = DayKey.of(time)
    val clock = DayLabel.time(time)
    return when (key) {
        today -> clock
        DayKey.addDays(today, -1) -> "yesterday $clock"
        else -> "${DayLabel.weekday(key)} $clock"
    }
}

/** "06" or "6 AM", for the hours 0 to 24 under a whole day. */
internal fun hourLabel(hour: Int): String =
    if (DayLabel.is24Hour) "$hour".padStart(2, '0') else DayLabel.hour(LocalTime.of(hour % 24, 0))

/** "Today, Thursday 24 December", for TalkBack. */
internal fun spokenDay(key: String, today: String): String {
    val full = DayLabel.format(key, "EEEEdMMMM")
    return if (key == today) "Today, $full" else full
}

/** "Run at 18:02, 55 min." */
internal val Workout.line: String get() = "$name at ${DayLabel.time(start)}, ${BriefEngine.duration(durationMinutes)}."

/** Numbers stay on one line with their units: "13 %", "7 h 40 min". */
internal val String.keepingUnits: String
    get() = replace(Regex("""(\d) (%|h\b|min\b|bpm\b|ms\b)"""), "$1\u00A0$2").replace(Regex("""(\d\u00A0h) (\d)"""), "$1\u00A0$2")
