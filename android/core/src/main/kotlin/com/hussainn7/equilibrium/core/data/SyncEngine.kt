package com.hussainn7.equilibrium.core.data

import com.hussainn7.equilibrium.core.model.DayRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

data class SyncProgress(val done: Int, val total: Int, val latest: SyncMetric?) {
    val fraction: Double get() = if (total == 0) 0.0 else done.toDouble() / total
}

@Serializable
data class SyncLogEntry(val metric: SyncMetric, val outcome: Outcome, val days: Int = 0, val message: String? = null) {
    @Serializable
    enum class Outcome {
        @SerialName("loaded") LOADED,
        @SerialName("empty") EMPTY,
        @SerialName("notShared") NOT_SHARED,
        @SerialName("failed") FAILED,
    }
}

data class SyncOutcome(val days: Map<String, DayRecord>, val log: List<SyncLogEntry>) {
    val failures: List<SyncLogEntry> get() = log.filter { it.outcome == SyncLogEntry.Outcome.FAILED }
    val loadedAnything: Boolean get() = log.any { it.outcome == SyncLogEntry.Outcome.LOADED }
}

/** Runs the steps of a source side by side. One failing metric never blocks the others. */
object SyncEngine {
    private const val PARALLEL_STEPS = 3

    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun run(
        source: HealthSource,
        existing: Map<String, DayRecord>,
        window: SyncWindow,
        now: Instant = Instant.now(),
        onProgress: (SyncProgress) -> Unit = {},
    ): SyncOutcome {
        val steps = source.steps(window)
        val table = DayTable(existing, window, now)
        val log = mutableListOf<SyncLogEntry>()
        onProgress(SyncProgress(0, steps.size, null))

        steps.asFlow()
            .flatMapMerge(PARALLEL_STEPS) { step -> flow { emit(step.metric to attempt(step)) } }
            .collect { (metric, result) ->
                log += result.fold(
                    onSuccess = { patch ->
                        patch.apply(table)
                        val outcome = if (patch.days > 0) SyncLogEntry.Outcome.LOADED else SyncLogEntry.Outcome.EMPTY
                        SyncLogEntry(metric, outcome, patch.days)
                    },
                    onFailure = { error ->
                        if (error is NotSharedException) {
                            SyncLogEntry(metric, SyncLogEntry.Outcome.NOT_SHARED)
                        } else {
                            SyncLogEntry(metric, SyncLogEntry.Outcome.FAILED, message = error.message)
                        }
                    },
                )
                onProgress(SyncProgress(log.size, steps.size, metric))
            }

        return SyncOutcome(table.days, log.sortedBy { it.metric })
    }

    private suspend fun attempt(step: SyncStep): Result<SyncStep.Patch> = try {
        Result.success(step.run())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
