package com.hussainn7.equilibrium.data.health

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.aggregate.AggregationResult
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.hussainn7.equilibrium.core.model.DayKey
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import kotlin.reflect.KClass

/** Queries, paging and the choice of origin for sums. Knows nothing about days or scores. */
internal class HealthConnectReader(private val client: HealthConnectClient, private val zone: ZoneId) {
    suspend fun <T : Record> forEachPage(type: KClass<T>, start: Instant, end: Instant, use: (List<T>) -> Unit) {
        var token: String? = null
        do {
            val page = client.readRecords(
                ReadRecordsRequest(type, TimeRangeFilter.between(start, end), pageSize = PAGE_SIZE, pageToken = token),
            )
            use(page.records)
            token = page.pageToken
        } while (!token.isNullOrEmpty())
    }

    suspend fun <T : Record> all(type: KClass<T>, start: Instant, end: Instant): List<T> =
        buildList { forEachPage(type, start, end, ::addAll) }

    /** Sums per calendar day. Health Connect removes what several apps counted twice. */
    suspend fun <T : Any> perDay(metric: AggregateMetric<T>, from: LocalDate, to: LocalDate): Map<String, T> {
        val range = TimeRangeFilter.between(from.atStartOfDay(), to.plusDays(1).atStartOfDay())
        return preferringFitbit { origins ->
            client.aggregateGroupByPeriod(AggregateGroupByPeriodRequest(setOf(metric), range, Period.ofDays(1), origins))
                .mapNotNull { group -> group.result[metric]?.let { group.startTime.toLocalDate().toString() to it } }
                .toMap()
        }
    }

    /** One number per day, made from that day's hourly sums. A day without a number is left out. */
    suspend fun <T : Any> perDayFromHours(
        metric: AggregateMetric<T>,
        start: Instant,
        end: Instant,
        number: (List<T>) -> Double?,
    ): Map<String, Double> {
        val range = TimeRangeFilter.between(start, end)
        return preferringFitbit { origins ->
            client.aggregateGroupByDuration(
                AggregateGroupByDurationRequest(setOf(metric), range, Duration.ofHours(1), origins),
            )
                .mapNotNull { hour -> hour.result[metric]?.let { DayKey.of(hour.startTime, zone) to it } }
                .groupBy({ it.first }, { it.second })
                .mapNotNull { (day, hours) -> number(hours)?.let { day to it } }
                .toMap()
        }
    }

    suspend fun totals(metrics: Set<AggregateMetric<*>>, start: Instant, end: Instant): AggregationResult =
        client.aggregate(AggregateRequest(metrics, TimeRangeFilter.between(start, end)))

    /** Day by day: the band's numbers where it has any, everyone's where it has none. */
    private suspend fun <T> preferringFitbit(query: suspend (Set<DataOrigin>) -> Map<String, T>): Map<String, T> =
        query(emptySet()) + query(setOf(DataOrigin(FITBIT)))

    private companion object {
        const val PAGE_SIZE = 1000
    }
}
