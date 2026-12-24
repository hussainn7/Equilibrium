package com.hussainn7.equilibrium.data.health

import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.units.Temperature
import androidx.health.connect.client.units.TemperatureDelta
import org.junit.Test
import java.time.ZoneOffset
import kotlin.test.assertEquals

class ReadingsTest {
    private val utc = ZoneOffset.UTC
    private val day = "2026-06-02"
    private val nights = sleepByDay(listOf(sleepRecord("01T23:00:00", "02T07:00:00")), utc)
        .mapValues { (_, sessions) -> sessions.single() }

    private fun reading(at: String, value: Double, origin: String = FITBIT) = hrvRecord(at, value, origin).reading(utc)

    private fun overnight(vararg readings: Reading) = overnight(readings.toList(), nights, listOf(day), utc)

    @Test
    fun manyReadingsAreAveragedInsideTheMainSleep() {
        val values = overnight(
            reading("01T20:00:00", 10.0), reading("01T23:30:00", 60.0),
            reading("02T03:00:00", 70.0), reading("02T12:00:00", 10.0),
        )
        assertEquals(mapOf(day to 65.0), values)
    }

    @Test
    fun aSingleSummaryCountsWhateverItsTime() {
        assertEquals(mapOf(day to 58.0), overnight(reading("02T12:00:00", 58.0)))
        assertEquals(mapOf(day to 58.0), overnight(reading("02T12:00:00", 58.0), reading("01T12:00:00", 9.0)))
    }

    @Test
    fun severalDaytimeReadingsAreNotANight() {
        assertEquals(emptyMap(), overnight(reading("02T12:00:00", 58.0), reading("02T15:00:00", 50.0)))
    }

    @Test
    fun fitbitWinsAndOthersFillIn() {
        assertEquals(mapOf(day to 60.0), overnight(reading("02T01:00:00", 60.0), reading("02T02:00:00", 90.0, OTHER)))
        assertEquals(mapOf(day to 90.0), overnight(reading("02T02:00:00", 90.0, OTHER)))
    }

    @Test
    fun smallHoursStandInForANightThatIsNotShared() {
        val readings = listOf(reading("02T01:00:00", 60.0), reading("02T05:00:00", 64.0), reading("02T15:00:00", 20.0))
        assertEquals(mapOf(day to 62.0), overnight(readings, emptyMap(), listOf(day), utc))
    }

    @Test
    fun latestValueOfTheDayWins() {
        val values = latestPerDay(
            listOf(reading("02T09:00:00", 55.0), reading("02T07:00:00", 57.0), reading("02T10:00:00", 70.0, OTHER)),
        )
        assertEquals(mapOf(day to 55.0), values)
    }

    @Test
    fun skinTemperatureIsBaselinePlusChange() {
        fun record(baseline: Temperature?) = SkinTemperatureRecord(
            startTime = time("01T23:00:00"), startZoneOffset = utc, endTime = time("02T07:00:00"), endZoneOffset = utc,
            metadata = writtenBy(FITBIT), baseline = baseline,
            deltas = listOf(
                SkinTemperatureRecord.Delta(time("02T01:00:00"), TemperatureDelta.celsius(0.5)),
                SkinTemperatureRecord.Delta(time("02T02:00:00"), TemperatureDelta.celsius(-0.25)),
            ),
        )
        assertEquals(listOf(34.5, 33.75), record(Temperature.celsius(34.0)).readings(utc).map { it.value })
        assertEquals(listOf(33.5, 32.75), record(null).readings(utc).map { it.value })
    }
}
