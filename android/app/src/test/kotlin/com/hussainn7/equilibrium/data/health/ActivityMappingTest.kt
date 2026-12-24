package com.hussainn7.equilibrium.data.health

import androidx.health.connect.client.records.ExerciseSessionRecord.Companion.EXERCISE_TYPE_BIKING
import androidx.health.connect.client.records.ExerciseSessionRecord.Companion.EXERCISE_TYPE_RUNNING
import com.hussainn7.equilibrium.core.model.HRSample
import org.junit.Test
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ActivityMappingTest {
    @Test
    fun heartRateIsAveragedPerMinuteAcrossRecordsAndSplitByDay() {
        val minutes = MinuteAverages()
        minutes.add(heartRateRecord("01T23:59:00", "02T00:00:30", "01T23:59:05" to 60, "01T23:59:50" to 63, "02T00:00:10" to 70))
        minutes.add(heartRateRecord("02T00:00:40", "02T00:00:50", "02T00:00:45" to 80))
        assertEquals(
            mapOf(
                "2026-06-01" to listOf(HRSample(time("01T23:59:00"), 61.5)),
                "2026-06-02" to listOf(HRSample(time("02T00:00:00"), 75.0)),
            ),
            minutes.byDay(ZoneOffset.UTC),
        )
    }

    @Test
    fun aDayWithFitbitHeartRateIgnoresOtherApps() {
        val minutes = MinuteAverages()
        minutes.add(heartRateRecord("01T10:00:00", "01T10:01:00", "01T10:00:00" to 99, origin = OTHER))
        minutes.add(heartRateRecord("02T10:00:00", "02T10:01:00", "02T10:00:00" to 99, origin = OTHER))
        minutes.add(heartRateRecord("02T11:00:00", "02T11:01:00", "02T11:00:00" to 60))
        val days = minutes.byDay(ZoneOffset.UTC)
        assertEquals(listOf(99.0), days["2026-06-01"]?.map { it.bpm })
        assertEquals(listOf(60.0), days["2026-06-02"]?.map { it.bpm })
    }

    @Test
    fun workoutRecordedTwiceCountsOnce() {
        val run = exerciseRecord("02T17:00:00", "02T18:00:00", EXERCISE_TYPE_RUNNING)
        val copy = exerciseRecord("02T17:01:00", "02T18:01:00", EXERCISE_TYPE_RUNNING, origin = OTHER)
        val ride = exerciseRecord("02T08:00:00", "02T09:00:00", EXERCISE_TYPE_BIKING, origin = OTHER)
        assertEquals(listOf(ride, run), uniqueWorkouts(listOf(copy, run, ride)))
    }

    @Test
    fun workoutKeepsItsTitleAndTotals() {
        val totals = WorkoutTotals(averageHR = 150.0, calories = 500.0)
        val run = exerciseRecord("02T17:00:00", "02T18:00:00", EXERCISE_TYPE_RUNNING).workout(totals)
        assertEquals("Run", run.name)
        assertEquals(150.0, run.averageHR)
        assertEquals(500.0, run.calories)
        assertNull(run.distanceMeters)
        assertEquals(60.0, run.durationMinutes)
        val named = exerciseRecord("02T17:00:00", "02T18:00:00", EXERCISE_TYPE_RUNNING, title = "Parkrun")
        assertEquals("Parkrun", named.workout(totals).name)
    }

    @Test
    fun activeCaloriesAreWhatComesOnTopOfRest() {
        val day = List(20) { 70.0 } + listOf(100.0, 400.0, 90.0) + 12.0
        assertEquals(30.0 + 330.0 + 20.0, activeCalories(day))
        assertNull(activeCalories(List(24) { 70.0 }), "one flat total says nothing about activity")
        assertNull(activeCalories(listOf(70.0, 45.0)), "the second hour is only quieter because it is not over")
    }
}
