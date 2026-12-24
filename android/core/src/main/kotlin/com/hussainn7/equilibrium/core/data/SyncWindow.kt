package com.hussainn7.equilibrium.core.data

import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord

/** Which days to fetch, up to today. Each kind of data has its own first day. */
class SyncWindow private constructor(
    val to: String,
    private val starts: Map<SyncMetric, String>,
    /** Kinds without any synced data so far. */
    private val new: Set<SyncMetric>,
) {
    /** The same days for everything, all of them new. */
    constructor(from: String, to: String) :
        this(to, SyncMetric.entries.associateWith { from }, SyncMetric.entries.toSet())

    fun from(metric: SyncMetric): String = starts.getValue(metric)

    /** Nothing of this kind has been synced yet, so an empty reply says nothing about what is stored. */
    fun isNew(metric: SyncMetric): Boolean = metric in new

    /** Leaves out the days before [day]. */
    fun notBefore(day: String) = SyncWindow(to, starts.mapValues { maxOf(it.value, day) }, new)

    companion object {
        const val HISTORY_DAYS = 90
        const val HEART_RATE_DAYS = 28

        /** Bands upload late and sleep gets re-scored, so recent days are always fetched again. */
        private const val OVERLAP_DAYS = 4

        /**
         * The first sync looks back 90 days. Later ones begin a few days before the last value
         * that arrived, for each kind on its own. So a request that failed, or a band that was
         * away for a week, gets everything it missed.
         */
        fun next(days: Map<String, DayRecord>, today: String = DayKey.today()): SyncWindow {
            val synced = days.values.filter { it.syncedAt != null }
            val recent = DayKey.addDays(today, -OVERLAP_DAYS)
            val last = SyncMetric.entries.associateWith { metric ->
                synced.filter(metric::isIn).maxOfOrNull { it.date }
            }
            val starts = last.mapValues { (metric, day) ->
                // Heart rate is heavy, and only the last four weeks count for the load.
                val length = if (metric == SyncMetric.HEART_RATE) HEART_RATE_DAYS else HISTORY_DAYS
                val oldest = DayKey.addDays(today, 1 - length)
                if (day == null) oldest else minOf(maxOf(oldest, DayKey.addDays(day, -OVERLAP_DAYS)), recent)
            }
            return SyncWindow(today, starts, last.filterValues { it == null }.keys)
        }
    }
}
