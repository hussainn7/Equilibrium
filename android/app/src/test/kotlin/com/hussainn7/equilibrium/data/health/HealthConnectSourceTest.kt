package com.hussainn7.equilibrium.data.health

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.permission.HealthPermission.Companion.PERMISSION_READ_HEALTH_DATA_HISTORY
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.time.TimeRangeFilter
import com.hussainn7.equilibrium.core.data.SyncEngine
import com.hussainn7.equilibrium.core.data.SyncLogEntry.Outcome
import com.hussainn7.equilibrium.core.data.SyncMetric
import com.hussainn7.equilibrium.core.data.SyncWindow
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.HRVKind
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import kotlin.reflect.KClass
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class HealthConnectSourceTest {
    private val window = SyncWindow(from = "2026-06-01", to = "2026-06-03", heartRateFrom = "2026-06-02")

    private fun permissions(vararg types: KClass<out Record>) =
        types.map { HealthPermission.getReadPermission(it) }.toSet()

    private fun source(client: FakeClient, granted: Set<String>, hasSkinTemperature: Boolean = true) =
        HealthConnectSource(client, granted, hasSkinTemperature, ZoneOffset.UTC, now = time("03T12:00:00"))

    /** An hour by hour burn of 80 at rest, and 500 more at 5 in the afternoon. */
    private fun burned(day: String, hours: IntRange) = hours.associate { hour ->
        time("${day}T%02d:00:00".format(hour)) to if (hour == 17) 580.0 else 80.0
    }

    @Test
    fun readsEveryPageAndReportsWhatIsNotShared() = runTest {
        val client = FakeClient(
            listOf(sleepRecord("01T23:00:00", "02T07:00:00")) +
                List(5) { hrvRecord("02T0${it + 1}:00:00", 50.0 + it) } +
                List(3) { heartRateRecord("02T0$it:00:00", "02T0$it:01:00", "02T0$it:00:00" to 60) },
        )
        val granted = permissions(
            SleepSessionRecord::class, HeartRateVariabilityRmssdRecord::class, HeartRateRecord::class,
        )
        val outcome = SyncEngine.run(source(client, granted), emptyMap(), window)

        val day = assertNotNull(outcome.days["2026-06-02"])
        assertEquals(52.0, day.hrv)
        assertEquals(HRVKind.RMSSD, day.hrvKind)
        assertEquals(480.0, day.mainSleep?.minutesAsleep)
        assertEquals(3, day.hrSamples.size)
        assertNotNull(day.hrSyncedAt)
        val outcomes = outcome.log.associate { it.metric to it.outcome }
        assertEquals(SyncMetric.entries.toSet(), outcomes.keys)
        assertEquals(
            setOf(SyncMetric.SLEEP, SyncMetric.HRV, SyncMetric.HEART_RATE),
            outcomes.filterValues { it == Outcome.LOADED }.keys,
        )
        assertEquals(9, outcomes.values.count { it == Outcome.NOT_SHARED })
        assertEquals(1, client.reads.count { it.recordType == SleepSessionRecord::class }, "nights are read once")
    }

    @Test
    fun activeCaloriesComeOnlyFromHoursThatWereRecorded() = runTest {
        val client = FakeClient(
            emptyList(),
            burned = mapOf(OTHER to burned("01", 0..23), FITBIT to burned("02", 0..23) + burned("03", 0..11)),
        )
        val outcome = SyncEngine.run(source(client, permissions(TotalCaloriesBurnedRecord::class)), emptyMap(), window)
        assertEquals(500.0, outcome.days["2026-06-01"]?.activeCalories, "Fitbit has nothing here, so the other app counts")
        assertEquals(500.0, outcome.days["2026-06-02"]?.activeCalories)
        assertNull(outcome.days["2026-06-03"], "a quiet morning, and the afternoon is still to come")
    }

    @Test
    fun aWorkoutWithoutCaloriesStaysWithoutThem() = runTest {
        val run = exerciseRecord("02T17:00:00", "02T18:00:00", ExerciseSessionRecord.EXERCISE_TYPE_RUNNING)
        val granted = permissions(ExerciseSessionRecord::class, TotalCaloriesBurnedRecord::class)
        suspend fun calories(burned: Map<String, Map<Instant, Double>>): Double? {
            val outcome = SyncEngine.run(source(FakeClient(listOf(run), burned = burned), granted), emptyMap(), window)
            return assertNotNull(outcome.days["2026-06-02"]).workouts.single().calories
        }
        assertNull(calories(emptyMap()))
        assertEquals(580.0, calories(mapOf(FITBIT to burned("02", 0..23))))
    }

    @Test
    fun skinTemperatureIsLeftOutWhereThePhoneCannotStoreIt() {
        val steps = source(FakeClient(emptyList()), emptySet(), hasSkinTemperature = false).steps(window)
        assertFalse(steps.any { it.metric == SyncMetric.SKIN_TEMP })
        assertEquals(SyncMetric.entries.size - 1, steps.size)
    }

    @Test
    fun withoutTheHistoryPermissionNothingOlderThanThirtyDaysIsRead() = runTest {
        val long = SyncWindow(from = "2026-04-02", to = "2026-06-30", heartRateFrom = "2026-04-02")
        val sleep = permissions(SleepSessionRecord::class)
        suspend fun firstRead(granted: Set<String>): TimeRangeFilter {
            val client = FakeClient(emptyList())
            SyncEngine.run(source(client, granted), emptyMap(), long)
            return client.reads.single().timeRangeFilter
        }
        val end = Instant.parse("2026-07-01T00:00:00Z")
        assertEquals(TimeRangeFilter.between(Instant.parse("2026-06-01T00:00:00Z"), end), firstRead(sleep))
        assertEquals(
            TimeRangeFilter.between(Instant.parse("2026-04-01T00:00:00Z"), end),
            firstRead(sleep + PERMISSION_READ_HEALTH_DATA_HISTORY),
        )
    }

    /** The day before the window is read to find nights that began then, but it is not complete. */
    @Test
    fun aHalfReadDayNeverReplacesAStoredOne() = runTest {
        val nap = sleepRecord("02T14:00:00", "02T14:30:00")
        val stored = DayRecord("2026-06-02", hrv = 60.0)
        val late = SyncWindow(from = "2026-06-03", to = "2026-06-04", heartRateFrom = "2026-06-01")
        val outcome = SyncEngine.run(
            source(FakeClient(listOf(nap)), permissions(SleepSessionRecord::class)), mapOf("2026-06-02" to stored), late,
        )
        assertEquals(stored, outcome.days["2026-06-02"])
        assertNull(outcome.days["2026-06-03"])
    }
}
