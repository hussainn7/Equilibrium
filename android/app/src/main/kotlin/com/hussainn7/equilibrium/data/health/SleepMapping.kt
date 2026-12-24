package com.hussainn7.equilibrium.data.health

import androidx.health.connect.client.records.SleepSessionRecord
import com.hussainn7.equilibrium.core.model.SleepSession
import com.hussainn7.equilibrium.core.model.SleepStage
import com.hussainn7.equilibrium.core.model.StageSpan
import com.hussainn7.equilibrium.core.model.minutesBetween
import java.time.ZoneId

/** Sleep dated by the day it ended. The longest sleep of a day is the main one. */
internal fun sleepByDay(records: List<SleepSessionRecord>, zone: ZoneId): Map<String, List<SleepSession>> = records
    .map { it to it.session() }
    .sortedWith(
        compareByDescending<Pair<SleepSessionRecord, SleepSession>> { (record, _) -> record.isFromFitbit }
            .thenByDescending { (_, session) -> session.stages.size }
            .thenByDescending { (_, session) -> session.minutesAsleep },
    )
    .withoutOverlaps(start = { it.second.start }, end = { it.second.end })
    .groupBy({ (record, _) -> dayOf(record.endTime, record.endZoneOffset, zone) }, { it.second })
    .mapValues { (_, sessions) ->
        val main = sessions.maxBy { it.minutesAsleep }
        sessions.sortedBy { it.start }.map { it.copy(isMainSleep = it === main) }
    }

private val SleepSessionRecord.isFromFitbit get() = metadata.dataOrigin.packageName == FITBIT

internal fun SleepSessionRecord.session(): SleepSession {
    val spans = stages.map { StageSpan(stage(it.stage), it.startTime, it.endTime) }.sortedBy { it.start }
    val inBed = minutesBetween(startTime, endTime)
    val asleep = spans.filter { it.stage.isAsleep }.sumOf { it.minutes }
    // Asleep and awake alone is not a stage breakdown.
    val hasStages = spans.any { it.stage == SleepStage.DEEP || it.stage == SleepStage.REM }
    return SleepSession(
        id = metadata.id.ifEmpty { "sleep-${startTime.epochSecond}" },
        start = startTime,
        end = endTime,
        minutesAsleep = if (asleep > 0) asleep.coerceAtMost(inBed) else inBed,
        minutesAwake = spans.filter { it.stage == SleepStage.AWAKE }.sumOf { it.minutes },
        stages = if (hasStages) spans else emptyList(),
        isMainSleep = false,
    )
}

private fun stage(type: Int): SleepStage = when (type) {
    SleepSessionRecord.STAGE_TYPE_AWAKE,
    SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
    SleepSessionRecord.STAGE_TYPE_OUT_OF_BED,
    -> SleepStage.AWAKE
    SleepSessionRecord.STAGE_TYPE_LIGHT, SleepSessionRecord.STAGE_TYPE_SLEEPING -> SleepStage.LIGHT
    SleepSessionRecord.STAGE_TYPE_DEEP -> SleepStage.DEEP
    SleepSessionRecord.STAGE_TYPE_REM -> SleepStage.REM
    else -> SleepStage.UNKNOWN
}
