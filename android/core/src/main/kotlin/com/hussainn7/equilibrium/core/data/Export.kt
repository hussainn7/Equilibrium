package com.hussainn7.equilibrium.core.data

import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.JournalEntry
import kotlinx.serialization.Serializable
import java.time.Instant

/** The file people take with them. Both apps write it in the same shape. */
@Serializable
data class Export(
    val version: Int = 1,
    val days: Map<String, DayRecord>,
    val journal: Map<String, JournalEntry>,
) {
    /**
     * Adds this file to what is already on the phone. Of two versions of a day the one
     * synced last wins; journal entries come from the file. Anything can be in a file, so
     * what doesn't belong to a real day is left out: it would upset every calculation.
     */
    fun mergedInto(days: Map<String, DayRecord>, journal: Map<String, JournalEntry>): Export {
        val merged = days.toMutableMap()
        for ((key, imported) in this.days) {
            if (!isDay(key) || imported.date != key) continue
            val current = merged[key]
            if (current == null || current.synced < imported.synced) merged[key] = imported
        }
        return copy(days = merged, journal = journal + this.journal.filter { (key, entry) -> isDay(key) && entry.date == key })
    }

    private fun isDay(key: String): Boolean =
        DayKey.date(key)?.toString() == key && key <= DayKey.addDays(DayKey.today(), 1)

    private val DayRecord.synced: Instant get() = syncedAt ?: Instant.MIN
}
