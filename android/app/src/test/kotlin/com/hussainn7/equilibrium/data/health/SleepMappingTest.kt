package com.hussainn7.equilibrium.data.health

import androidx.health.connect.client.records.SleepSessionRecord.Companion.STAGE_TYPE_AWAKE
import androidx.health.connect.client.records.SleepSessionRecord.Companion.STAGE_TYPE_AWAKE_IN_BED
import androidx.health.connect.client.records.SleepSessionRecord.Companion.STAGE_TYPE_DEEP
import androidx.health.connect.client.records.SleepSessionRecord.Companion.STAGE_TYPE_LIGHT
import androidx.health.connect.client.records.SleepSessionRecord.Companion.STAGE_TYPE_REM
import androidx.health.connect.client.records.SleepSessionRecord.Companion.STAGE_TYPE_SLEEPING
import com.hussainn7.equilibrium.core.model.SleepStage
import org.junit.Test
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SleepMappingTest {
    private val stages = listOf(
        stage("02T00:10:00", "02T04:00:00", STAGE_TYPE_LIGHT),
        stage("01T23:00:00", "01T23:10:00", STAGE_TYPE_AWAKE_IN_BED),
        stage("01T23:10:00", "02T00:10:00", STAGE_TYPE_DEEP),
        stage("02T04:00:00", "02T06:55:00", STAGE_TYPE_REM),
        stage("02T06:55:00", "02T07:00:00", STAGE_TYPE_AWAKE),
    )

    @Test
    fun nightIsDatedByTheMorningAndCountsOnlySleep() {
        val nights = sleepByDay(listOf(sleepRecord("01T23:00:00", "02T07:00:00", stages = stages)), ZoneOffset.UTC)
        assertEquals(setOf("2026-06-02"), nights.keys)
        val night = nights.getValue("2026-06-02").single()
        assertEquals(465.0, night.minutesAsleep)
        assertEquals(15.0, night.minutesAwake)
        assertEquals(
            listOf(SleepStage.AWAKE, SleepStage.DEEP, SleepStage.LIGHT, SleepStage.REM, SleepStage.AWAKE),
            night.stages.map { it.stage },
        )
        assertTrue(night.isMainSleep)
    }

    @Test
    fun dayFollowsTheClockWhereThePersonSlept() {
        val tokyo = sleepRecord("01T14:00:00", "01T22:00:00", offset = ZoneOffset.ofHours(9))
        assertEquals(setOf("2026-06-02"), sleepByDay(listOf(tokyo), ZoneOffset.UTC).keys)
    }

    @Test
    fun longestSleepIsMainAndTheNapStays() {
        val day = sleepByDay(
            listOf(sleepRecord("02T14:00:00", "02T14:30:00"), sleepRecord("01T23:00:00", "02T07:00:00")),
            ZoneOffset.UTC,
        ).getValue("2026-06-02")
        assertEquals(listOf(true, false), day.map { it.isMainSleep })
        assertEquals(listOf(480.0, 30.0), day.map { it.minutesAsleep }, "no stages means asleep all the time")
    }

    @Test
    fun fitbitWinsOverALongerNightFromAnotherApp() {
        val day = sleepByDay(
            listOf(
                sleepRecord("01T22:00:00", "02T08:00:00", OTHER, stages = stages),
                sleepRecord("01T23:00:00", "02T07:00:00", FITBIT),
            ),
            ZoneOffset.UTC,
        ).getValue("2026-06-02")
        assertEquals(480.0, day.single().minutesAsleep)
    }

    @Test
    fun withoutFitbitTheMoreDetailedNightWins() {
        val day = sleepByDay(
            listOf(
                sleepRecord("01T22:00:00", "02T08:00:00", "com.example.phone"),
                sleepRecord("01T23:00:00", "02T07:00:00", OTHER, stages = stages),
            ),
            ZoneOffset.UTC,
        ).getValue("2026-06-02")
        assertEquals(5, day.single().stages.size)
    }

    @Test
    fun asleepAndAwakeAloneIsNotAStageChart() {
        val record = sleepRecord(
            "01T23:00:00", "02T07:00:00",
            stages = listOf(
                stage("01T23:00:00", "02T06:00:00", STAGE_TYPE_SLEEPING),
                stage("02T06:00:00", "02T07:00:00", STAGE_TYPE_AWAKE),
            ),
        )
        val session = record.session()
        assertTrue(session.stages.isEmpty())
        assertEquals(420.0, session.minutesAsleep)
        assertEquals(60.0, session.minutesAwake)
    }
}
