package com.hussainn7.equilibrium.data.health

import androidx.health.connect.client.records.HeartRateRecord
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.HRSample
import java.time.Instant
import java.time.ZoneId

/**
 * Averages heart rate per minute while pages arrive. A band writes a value every few
 * seconds, so a month of them should never sit in memory at once.
 */
internal class MinuteAverages {
    private class Sum(var total: Long = 0, var count: Int = 0)

    private val fitbit = HashMap<Long, Sum>()
    private val others = HashMap<Long, Sum>()

    fun add(record: HeartRateRecord) {
        val minutes = if (record.metadata.dataOrigin.packageName == FITBIT) fitbit else others
        for (sample in record.samples) {
            val sum = minutes.getOrPut(sample.time.epochSecond / 60) { Sum() }
            sum.total += sample.beatsPerMinute
            sum.count += 1
        }
    }

    fun byDay(zone: ZoneId): Map<String, List<HRSample>> = byDay(others, zone) + byDay(fitbit, zone)

    private fun byDay(minutes: Map<Long, Sum>, zone: ZoneId): Map<String, List<HRSample>> = minutes
        .map { (minute, sum) -> HRSample(Instant.ofEpochSecond(minute * 60), sum.total.toDouble() / sum.count) }
        .sortedBy { it.t }
        .groupBy { DayKey.of(it.t, zone) }
}
