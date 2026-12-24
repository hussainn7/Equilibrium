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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import java.io.File
import java.io.IOException

/**
 * Everything the app keeps on disk: one JSON file for synced days and one for the
 * journal. Nothing here ever leaves the phone.
 */
class DayStore(private val directory: File) {
    private val daysFile = File(directory, "days.json")
    private val journalFile = File(directory, "journal.json")

    suspend fun loadDays(): Map<String, DayRecord> = read(daysFile)

    suspend fun loadJournal(): Map<String, JournalEntry> = read(journalFile)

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
        for (file in listOf(daysFile, journalFile)) {
            file.delete()
            file.damaged.delete()
        }
    }

    /**
     * An entry that can't be read never takes the others with it. The file it was in is
     * kept next to the new one.
     */
    private suspend inline fun <reified T> read(file: File): Map<String, T> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext emptyMap()
        try {
            EquilibriumJson.decodeFromString<Map<String, T>>(file.readText())
        } catch (_: IOException) {
            file.renameTo(file.damaged)
            emptyMap()
        } catch (_: SerializationException) {
            file.copyTo(file.damaged, overwrite = true)
            readableEntries(file.readText())
        }
    }

    private inline fun <reified T> readableEntries(text: String): Map<String, T> {
        val all = try {
            EquilibriumJson.parseToJsonElement(text) as? JsonObject
        } catch (_: SerializationException) {
            null
        }
        return buildMap {
            for ((key, value) in all.orEmpty()) {
                try {
                    put(key, EquilibriumJson.decodeFromJsonElement<T>(value))
                } catch (_: SerializationException) {
                    // The next save leaves it out.
                }
            }
        }
    }

    private val File.damaged get() = resolveSibling("$nameWithoutExtension.damaged.json")

    private suspend inline fun <reified T> write(value: Map<String, T>, file: File) = withContext(Dispatchers.IO) {
        directory.mkdirs()
        file.writeAtomically(EquilibriumJson.encodeToString(value))
    }

    companion object {
        /** Minute-by-minute heart rate is dropped after this many days. What the load needs of it stays. */
        const val HEART_RATE_DAYS = 100
    }
}
