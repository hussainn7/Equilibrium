package com.hussainn7.equilibrium.core.data

import com.hussainn7.equilibrium.core.engine.LoadConfig
import com.hussainn7.equilibrium.core.engine.LoadEngine
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.JournalEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File
import java.io.IOException

/**
 * Everything the app keeps on disk: one JSON file for synced days and one for the
 * journal. Nothing here ever leaves the phone.
 */
class DayStore(private val directory: File) {
    private val daysFile = File(directory, "days.json")
    private val journalFile = File(directory, "journal.json")

    suspend fun loadDays(): Map<String, DayRecord> = read(daysFile) ?: emptyMap()

    suspend fun loadJournal(): Map<String, JournalEntry> = read(journalFile) ?: emptyMap()

    suspend fun saveDays(days: Map<String, DayRecord>, today: String = DayKey.today(), config: LoadConfig = LoadConfig()) {
        val cutoff = DayKey.addDays(today, -HEART_RATE_DAYS)
        val trimmed = days.mapValues { (_, day) ->
            if (day.date >= cutoff || day.hrSamples.isEmpty()) return@mapValues day
            day.copy(hrSamples = emptyList(), zoneMinutes = LoadEngine.day(day, config).zoneMinutes)
        }
        write(trimmed, daysFile)
    }

    suspend fun saveJournal(journal: Map<String, JournalEntry>) = write(journal, journalFile)

    suspend fun wipe() = withContext(Dispatchers.IO) {
        daysFile.delete()
        journalFile.delete()
        Unit
    }

    private suspend inline fun <reified T> read(file: File): T? = withContext(Dispatchers.IO) {
        try {
            EquilibriumJson.decodeFromString<T>(file.readText())
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        }
    }

    private suspend inline fun <reified T> write(value: Map<String, T>, file: File) = withContext(Dispatchers.IO) {
        directory.mkdirs()
        file.writeAtomically(EquilibriumJson.encodeToString(value))
    }

    companion object {
        /** Minute-by-minute heart rate is dropped after this many days. What the load needs of it stays. */
        const val HEART_RATE_DAYS = 100
    }
}
