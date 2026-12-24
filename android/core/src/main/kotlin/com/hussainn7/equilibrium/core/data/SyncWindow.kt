package com.hussainn7.equilibrium.core.data

import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import java.time.ZoneId

/** Which days to fetch. Heart rate is heavy, so it usually covers fewer days. */
data class SyncWindow(val from: String, val to: String, val heartRateFrom: String) {
    companion object {
        const val HISTORY_DAYS = 90
        const val HEART_RATE_DAYS = 28

        /** Bands upload late and sleep gets re-scored, so recent days are always fetched again. */
        private const val OVERLAP_DAYS = 4

        /** The first sync looks back 90 days. Later ones only fetch what can have changed. */
        fun next(
            days: Map<String, DayRecord>,
            today: String = DayKey.today(),
            zone: ZoneId = ZoneId.systemDefault(),
        ): SyncWindow {
            val oldest = DayKey.addDays(today, -(HISTORY_DAYS - 1))
            val lastSynced = days.values.filter { it.syncedAt != null }.maxOfOrNull { it.date }
            val from = lastSynced?.let { maxOf(oldest, DayKey.addDays(it, -OVERLAP_DAYS)) } ?: oldest
            val heartRateFrom = DayKey.last(HEART_RATE_DAYS, today)
                .firstOrNull { days[it]?.isHeartRateFinal(zone) != true } ?: today
            return SyncWindow(from = minOf(from, today), to = today, heartRateFrom = heartRateFrom)
        }
    }
}
