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
    /** Only what belongs to a real day. Anything can be in a file, and the rest would upset every calculation. */
    fun checked(): Export = copy(
        days = days.filter { (key, day) -> isDay(key) && day.date == key },
        journal = journal.filter { (key, entry) -> isDay(key) && entry.date == key },
    )

    /**
     * Adds this file to what is already on the phone. Of two versions of a day the one
     * synced last wins; journal entries come from the file.
     */
    fun mergedInto(days: Map<String, DayRecord>, journal: Map<String, JournalEntry>): Export {
        val file = checked()
        val merged = days.toMutableMap()
        for ((key, imported) in file.days) {
            val current = merged[key]
            if (current == null || current.synced < imported.synced) merged[key] = imported
        }
        return copy(days = merged, journal = journal + file.journal)
    }

    private fun isDay(key: String): Boolean =
        DayKey.date(key)?.toString() == key && key <= DayKey.addDays(DayKey.today(), 1)

    private val DayRecord.synced: Instant get() = syncedAt ?: Instant.MIN
}
