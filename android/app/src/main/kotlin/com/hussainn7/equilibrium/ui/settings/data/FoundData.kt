package com.hussainn7.equilibrium.ui.settings.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hussainn7.equilibrium.core.data.SyncMetric
import com.hussainn7.equilibrium.core.data.SyncWindow
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * What the phone holds per kind of data, counted from the days themselves. The log of a sync
 * only covers the few days it fetched.
 */
@Immutable
data class FoundData(val kinds: List<Kind>) {
    data class Kind(val metric: SyncMetric, val days: Int, val latest: String?)

    val nights: Int get() = kinds.first { it.metric == SyncMetric.SLEEP }.days
    val isEmpty: Boolean get() = kinds.all { it.days == 0 }

    companion object {
        fun count(days: Map<String, DayRecord>, today: String): FoundData {
            val from = DayKey.addDays(today, 1 - SyncWindow.HISTORY_DAYS)
            val recent = days.values.filter { it.date >= from }
            return FoundData(
                shownMetrics.map { metric ->
                    val with = recent.filter { it.has(metric) }
                    Kind(metric, with.size, with.maxOfOrNull { it.date })
                },
            )
        }
    }
}

private fun DayRecord.has(metric: SyncMetric): Boolean = when (metric) {
    SyncMetric.SLEEP -> sleepSessions.isNotEmpty()
    SyncMetric.HRV -> hrv != null
    SyncMetric.RESTING_HR -> restingHR != null
    SyncMetric.RESPIRATORY_RATE -> respiratoryRate != null
    SyncMetric.SPO2 -> spo2 != null
    SyncMetric.SKIN_TEMP -> skinTemp != null
    SyncMetric.WORKOUTS -> workouts.isNotEmpty()
    SyncMetric.STEPS -> steps != null
    SyncMetric.DISTANCE -> distanceMeters != null
    SyncMetric.CALORIES -> activeCalories != null
    SyncMetric.VO2_MAX -> vo2Max != null
    // Only recent days keep every value.
    SyncMetric.HEART_RATE -> hrSamples.isNotEmpty() || zoneMinutes != null
}

/** Counted away from the main thread; null until the first count is done. */
@Composable
fun rememberFoundData(): State<FoundData?> {
    val days by LocalRepository.current.days.collectAsStateWithLifecycle()
    val today = LocalApp.current.today
    return produceState(null, days, today) { value = withContext(Dispatchers.Default) { FoundData.count(days, today) } }
}
