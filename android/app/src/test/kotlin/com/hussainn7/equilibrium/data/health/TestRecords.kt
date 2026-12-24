package com.hussainn7.equilibrium.data.health

import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.records.metadata.Metadata
import java.time.Instant
import java.time.ZoneOffset

const val OTHER = "com.example.watch"

fun time(text: String): Instant = Instant.parse("2026-06-${text}Z")

/** Only Health Connect itself can set an origin, so its constructor is hidden from Kotlin. */
fun writtenBy(origin: String): Metadata = Metadata::class.java.constructors
    .single { it.parameterCount == 7 }
    .newInstance(Metadata.RECORDING_METHOD_UNKNOWN, "", DataOrigin(origin), Instant.EPOCH, null, 0L, null) as Metadata

fun sleepRecord(
    start: String,
    end: String,
    origin: String = FITBIT,
    offset: ZoneOffset = ZoneOffset.UTC,
    stages: List<SleepSessionRecord.Stage> = emptyList(),
) = SleepSessionRecord(
    startTime = time(start), startZoneOffset = offset, endTime = time(end), endZoneOffset = offset,
    metadata = writtenBy(origin), stages = stages,
)

fun stage(start: String, end: String, type: Int) = SleepSessionRecord.Stage(time(start), time(end), type)

fun hrvRecord(at: String, value: Double, origin: String = FITBIT) =
    HeartRateVariabilityRmssdRecord(time(at), ZoneOffset.UTC, value, writtenBy(origin))

fun heartRateRecord(start: String, end: String, vararg samples: Pair<String, Long>, origin: String = FITBIT) =
    HeartRateRecord(
        startTime = time(start), startZoneOffset = null, endTime = time(end), endZoneOffset = null,
        samples = samples.map { (at, bpm) -> HeartRateRecord.Sample(time(at), bpm) }, metadata = writtenBy(origin),
    )

fun exerciseRecord(start: String, end: String, type: Int, title: String? = null, origin: String = FITBIT) =
    ExerciseSessionRecord(
        startTime = time(start), startZoneOffset = ZoneOffset.UTC, endTime = time(end), endZoneOffset = ZoneOffset.UTC,
        metadata = writtenBy(origin), exerciseType = type, title = title,
    )
