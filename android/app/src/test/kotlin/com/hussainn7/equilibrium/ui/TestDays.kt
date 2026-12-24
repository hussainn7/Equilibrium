package com.hussainn7.equilibrium.ui

import com.hussainn7.equilibrium.core.engine.Analyzer
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.HRVKind
import com.hussainn7.equilibrium.core.model.SleepSession
import com.hussainn7.equilibrium.core.model.SleepStage
import com.hussainn7.equilibrium.core.model.StageSpan
import java.time.LocalTime
import java.time.ZoneId

const val TODAY = "2026-12-24"

fun daysAgo(count: Int): String = DayKey.addDays(TODAY, -count)

/** A night that ends on [day], in the time zone the test runs in. */
fun night(day: String, bed: String = "23:00", wake: String = "07:00", asleep: Double = 460.0, isStaged: Boolean = true): SleepSession {
    val date = DayKey.date(day)!!
    val from = LocalTime.parse(bed)
    val zone = ZoneId.systemDefault()
    val start = date.minusDays(if (from.hour >= 12) 1 else 0).atTime(from).atZone(zone).toInstant()
    val end = date.atTime(LocalTime.parse(wake)).atZone(zone).toInstant()
    var time = start
    val stages = listOf(SleepStage.DEEP to 80.0, SleepStage.REM to 100.0, SleepStage.LIGHT to asleep - 180).map { (stage, minutes) ->
        val from = time
        time = from.plusSeconds((minutes * 60).toLong())
        StageSpan(stage, from, time)
    }
    return SleepSession("night-$day", start, end, asleep, minutesAwake = 0.0, stages = if (isStaged) stages else emptyList())
}

/** An ordinary day: slept enough, every vital where it always is. */
fun ordinary(day: String): DayRecord = DayRecord(
    day, hrv = 60.0, hrvKind = HRVKind.RMSSD, restingHR = 54.0, respiratoryRate = 14.2, spo2 = 97.0, skinTemp = 33.6, steps = 8000,
    sleepSessions = listOf(night(day)),
)

/** [count] days before today, worked out by the real engines. [change] makes a day special; null leaves it out. */
fun days(count: Int, today: DayRecord? = ordinary(TODAY), change: (daysAgo: Int, DayRecord) -> DayRecord? = { _, day -> day }): Map<String, DaySummary> {
    val past = (count downTo 1).mapNotNull { change(it, ordinary(daysAgo(it))) }
    return Analyzer.run((past + listOfNotNull(today)).associateBy { it.date })
}

fun Map<String, DaySummary>.before(day: String = TODAY, count: Int = 30): List<DaySummary> =
    DayKey.last(count, DayKey.addDays(day, -1)).mapNotNull(::get)
