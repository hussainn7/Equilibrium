package com.hussainn7.equilibrium.data.health

import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import com.hussainn7.equilibrium.core.engine.Stats
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.SleepSession
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** One measured value and the app that wrote it. */
data class Reading(val time: Instant, val day: String, val value: Double, val origin: String)

internal fun HeartRateVariabilityRmssdRecord.reading(zone: ZoneId) =
    Reading(time, dayOf(time, zoneOffset, zone), heartRateVariabilityMillis, metadata.dataOrigin.packageName)

internal fun RestingHeartRateRecord.reading(zone: ZoneId) =
    Reading(time, dayOf(time, zoneOffset, zone), beatsPerMinute.toDouble(), metadata.dataOrigin.packageName)

internal fun RespiratoryRateRecord.reading(zone: ZoneId) =
    Reading(time, dayOf(time, zoneOffset, zone), rate, metadata.dataOrigin.packageName)

internal fun OxygenSaturationRecord.reading(zone: ZoneId) =
    Reading(time, dayOf(time, zoneOffset, zone), percentage.value, metadata.dataOrigin.packageName)

internal fun Vo2MaxRecord.reading(zone: ZoneId) =
    Reading(time, dayOf(time, zoneOffset, zone), vo2MillilitersPerMinuteKilogram, metadata.dataOrigin.packageName)

/** Used when an app shares changes without saying from what. Only the change is ever shown. */
private const val ASSUMED_SKIN_BASELINE = 33.0

internal fun SkinTemperatureRecord.readings(zone: ZoneId): List<Reading> {
    val base = baseline?.inCelsius ?: ASSUMED_SKIN_BASELINE
    return deltas.map {
        Reading(it.time, dayOf(it.time, endZoneOffset, zone), base + it.delta.inCelsius, metadata.dataOrigin.packageName)
    }
}

/** For values that apps write once a day and may correct later. */
internal fun latestPerDay(readings: List<Reading>): Map<String, Double> = readings
    .groupBy { it.day }
    .mapValues { (_, day) -> day.preferFitbit { it.origin }.maxBy { it.time }.value }

/**
 * One value per night, dated by the morning. Some apps write a reading every few
 * minutes, others one summary stamped with any time of day. So this takes the average
 * while asleep, and otherwise the only value of the day.
 */
internal fun overnight(
    readings: List<Reading>,
    nights: Map<String, SleepSession>,
    days: List<String>,
    zone: ZoneId,
): Map<String, Double> {
    val byDay = readings.groupBy { it.day }
    return buildMap {
        for (day in days) {
            val (start, end) = nights[day]?.let { it.start to it.end } ?: smallHours(day, zone)
            val asleep = readings.filter { it.time in start..end }.preferFitbit { it.origin }
            val value = if (asleep.isNotEmpty()) {
                Stats.mean(asleep.map { it.value })
            } else {
                byDay[day]?.preferFitbit { it.origin }?.singleOrNull()?.value
            }
            if (value != null) put(day, value)
        }
    }
}

/** Stands in for a night that was not recorded or not shared. */
private fun smallHours(day: String, zone: ZoneId): Pair<Instant, Instant> {
    val midnight = checkNotNull(DayKey.startOfDay(day, zone))
    return midnight to midnight + Duration.ofHours(6)
}
