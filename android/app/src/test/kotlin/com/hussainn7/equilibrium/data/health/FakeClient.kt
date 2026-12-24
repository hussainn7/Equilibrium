package com.hussainn7.equilibrium.data.health

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.aggregate.AggregationResult
import androidx.health.connect.client.aggregate.AggregationResultGroupedByDuration
import androidx.health.connect.client.aggregate.AggregationResultGroupedByPeriod
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.response.ChangesResponse
import androidx.health.connect.client.response.InsertRecordsResponse
import androidx.health.connect.client.response.ReadRecordResponse
import androidx.health.connect.client.response.ReadRecordsResponse
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.reflect.KClass

/**
 * Serves records in small pages. The only sums are the calories burned per origin and hour; like
 * the real one, it makes up a resting burn for hours without any.
 */
class FakeClient(
    private val records: List<Record>,
    private val pageSize: Int = 2,
    private val burned: Map<String, Map<Instant, Double>> = emptyMap(),
) : HealthConnectClient {
    val reads = mutableListOf<ReadRecordsRequest<*>>()

    @Suppress("UNCHECKED_CAST")
    override suspend fun <T : Record> readRecords(request: ReadRecordsRequest<T>): ReadRecordsResponse<T> {
        reads += request
        val first = request.pageToken?.toInt() ?: 0
        val matching = records.filter { request.recordType.isInstance(it) }
        val next = (first + pageSize).takeIf { it < matching.size }
        return ReadRecordsResponse(matching.drop(first).take(pageSize) as List<T>, next?.toString())
    }

    override suspend fun aggregate(request: AggregateRequest): AggregationResult {
        val asked = Asked(request)
        val wantsCalories = TotalCaloriesBurnedRecord.ENERGY_TOTAL in asked.metrics
        return if (wantsCalories) burned(asked.start, asked.origins) else AggregationResult(emptyMap(), emptyMap(), emptySet())
    }

    override suspend fun aggregateGroupByDuration(
        request: AggregateGroupByDurationRequest,
    ): List<AggregationResultGroupedByDuration> {
        val asked = Asked(request)
        return generateSequence(asked.start) { it + Duration.ofHours(1) }.takeWhile { it < asked.end }.map { hour ->
            AggregationResultGroupedByDuration(burned(hour, asked.origins), hour, hour + Duration.ofHours(1), ZoneOffset.UTC)
        }.toList()
    }

    private fun burned(hour: Instant, filter: Set<DataOrigin>): AggregationResult {
        val origins = burned.filterKeys { filter.isEmpty() || DataOrigin(it) in filter }
        val sum = origins.values.mapNotNull { it[hour] }.takeIf { it.isNotEmpty() }?.sum() ?: MADE_UP
        return AggregationResult(
            emptyMap(), mapOf(TotalCaloriesBurnedRecord.ENERGY_TOTAL.metricKey to sum), origins.keys.map(::DataOrigin).toSet(),
        )
    }

    override suspend fun aggregateGroupByPeriod(request: AggregateGroupByPeriodRequest) =
        emptyList<AggregationResultGroupedByPeriod>()

    override val permissionController: PermissionController get() = TODO()
    override suspend fun insertRecords(records: List<Record>): InsertRecordsResponse = TODO()
    override suspend fun updateRecords(records: List<Record>) = TODO()
    override suspend fun deleteRecords(
        recordType: KClass<out Record>,
        recordIdsList: List<String>,
        clientRecordIdsList: List<String>,
    ) = TODO()
    override suspend fun deleteRecords(recordType: KClass<out Record>, timeRangeFilter: TimeRangeFilter) = TODO()
    override suspend fun <T : Record> readRecord(recordType: KClass<T>, recordId: String): ReadRecordResponse<T> = TODO()
    override suspend fun getChangesToken(request: ChangesTokenRequest): String = TODO()
    override suspend fun getChanges(changesToken: String): ChangesResponse = TODO()

    private companion object {
        const val MADE_UP = 65.1875
    }
}

/** What a request for sums asks for, which the library keeps to itself. */
private class Asked(private val request: Any) {
    private val range: TimeRangeFilter = field("timeRangeFilter")
    val metrics: Set<AggregateMetric<*>> = field("metrics")
    val origins: Set<DataOrigin> = field("dataOriginFilter")
    val start: Instant = checkNotNull(range.startTime)
    val end: Instant = checkNotNull(range.endTime)

    @Suppress("UNCHECKED_CAST")
    private fun <T> field(name: String): T =
        request.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(request) as T
}
