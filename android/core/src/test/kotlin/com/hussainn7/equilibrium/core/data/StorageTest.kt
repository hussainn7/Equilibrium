package com.hussainn7.equilibrium.core.data

import com.hussainn7.equilibrium.core.Fixtures
import com.hussainn7.equilibrium.core.at
import com.hussainn7.equilibrium.core.engine.Analyzer
import com.hussainn7.equilibrium.core.engine.BriefEngine
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.HRSample
import com.hussainn7.equilibrium.core.model.JournalEntry
import com.hussainn7.equilibrium.core.model.JournalFactor
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class StorageTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun storeRoundTrip() = runTest {
        val now = at("2026-06-17", 15.0)
        val demo = DemoData.generate(now = now)
        val store = DayStore(folder.root)
        store.saveDays(demo.days, today = "2026-06-17")
        store.saveJournal(demo.journal)

        val days = DayStore(folder.root).loadDays()
        assertEquals(120, days.size)
        assertEquals(demo.days["2026-06-16"]?.hrSamples, days["2026-06-16"]?.hrSamples)
        assertEquals(
            demo.days["2026-06-16"]?.mainSleep?.stages?.map { it.stage },
            days["2026-06-16"]?.mainSleep?.stages?.map { it.stage },
        )
        assertEquals(demo.journal, DayStore(folder.root).loadJournal())

        val all = Analyzer.run(days)
        val brief = BriefEngine.brief(all.getValue("2026-06-17"), isToday = true, hour = 15)
        val snapshot = assertNotNull(Snapshot.of(all, "2026-06-17", brief, isDemo = true, now = now))
        snapshot.write(folder.root)
        assertEquals(snapshot, Snapshot.read(folder.root))
        assertEquals(7, snapshot.week.size)

        store.wipe()
        assertEquals(emptyMap(), store.loadDays())
        assertEquals(emptyMap(), store.loadJournal())
    }

    @Test
    fun aDamagedFileLosesAsLittleAsPossible() = runTest {
        val store = DayStore(folder.root)
        val file = File(folder.root, "journal.json")
        // From a newer version, which knows more factors.
        val newer = """{"2026-06-01":{"date":"2026-06-01","factors":["sauna","moonlight"],"note":"late"},"2026-06-02":{"day":"?"}}"""
        file.writeText(newer)
        val left = mapOf("2026-06-01" to JournalEntry("2026-06-01", setOf(JournalFactor.SAUNA), "late"))
        assertEquals(left, store.loadJournal())
        assertEquals(left, store.loadJournal(), "also when nothing was saved in between")
        assertEquals(newer, File(folder.root, "journal.damaged.json").readText())

        val days = File(folder.root, "days.json")
        days.writeText("""{"2026-06-01":{"date":"2026-06-01","steps":5},"2026-06-02":{"date":"2026-06-02","syncedAt":"soon"}}""")
        assertEquals(mapOf("2026-06-01" to DayRecord("2026-06-01", steps = 5)), store.loadDays())
        days.writeText("{\"2026")
        assertEquals(emptyMap(), store.loadDays())
        store.wipe()
        assertEquals(emptyList(), folder.root.list().orEmpty().toList())
    }

    @Test
    fun oldHeartRateIsDropped() = runTest {
        val samples = listOf(HRSample(Instant.ofEpochSecond(1_780_000_000), 60.0))
        val store = DayStore(folder.root)
        val days = listOf("2026-03-08", "2026-03-09").associateWith { DayRecord(it, hrSamples = samples) }
        store.saveDays(days, today = "2026-06-17")
        assertEquals(listOf(0, 1), store.loadDays().values.map { it.hrSamples.size })
    }

    @Test
    fun filesLookLikeTheOnesFromIos() {
        val ours = Json.parseToJsonElement(EquilibriumJson.encodeToString(Fixtures.days))
        assertEquals(normalized(Json.parseToJsonElement(Fixtures.daysText)), normalized(ours))
    }

    @Test
    fun heartRateIsStoredAsWholeNumbersWherePossible() {
        val t = Instant.ofEpochSecond(1_781_668_800)
        assertEquals("[1781668800,58]", EquilibriumJson.encodeToString(HRSample(t, 58.0)))
        assertEquals("[1781668800,58.3]", EquilibriumJson.encodeToString(HRSample(t, 58.27)))
        assertEquals(HRSample(t, 58.0), EquilibriumJson.decodeFromString("[1781668800, 58]"))
    }

    @Test
    fun oldAndNewerFilesStillLoad() {
        val record: DayRecord = EquilibriumJson.decodeFromString("""{"date":"2026-06-17","hrv":61,"fromTheFuture":1}""")
        assertEquals(DayRecord("2026-06-17", hrv = 61.0), record)
    }

    @Test
    fun importKeepsTheDaySyncedLast() {
        fun day(key: String, steps: Int, synced: String?) =
            key to DayRecord(key, steps = steps, syncedAt = synced?.let(Instant::parse))

        val file = Export(
            days = mapOf(
                day("2026-06-01", 1, "2026-06-02T08:00:00Z"),
                day("2026-06-02", 2, "2026-06-02T08:00:00Z"),
                day("2026-06-03", 3, "2026-06-03T08:00:00Z"),
            ),
            journal = mapOf("2026-06-02" to JournalEntry("2026-06-02", setOf(JournalFactor.SAUNA))),
        )
        val phone = mapOf(day("2026-06-02", 20, "2026-06-03T08:00:00Z"), day("2026-06-03", 30, null))
        val journal = mapOf("2026-06-01" to JournalEntry("2026-06-01"), "2026-06-02" to JournalEntry("2026-06-02"))
        val merged = file.mergedInto(phone, journal)
        assertEquals(listOf(1, 20, 3), merged.days.toSortedMap().values.map { it.steps })
        assertEquals(setOf(JournalFactor.SAUNA), merged.journal["2026-06-02"]?.factors)
        assertEquals(2, merged.journal.size)
        assertNull(merged.days["2026-06-04"])
    }

    @Test
    fun importLeavesOutWhatIsNoDay() {
        val odd = listOf("", "soon", "2026-02-30", "2026-6-1", "9999-01-01")
        val file = Export(days = odd.associateWith(::DayRecord), journal = odd.associateWith(::JournalEntry))
        assertEquals(Export(days = emptyMap(), journal = emptyMap()), file.mergedInto(emptyMap(), emptyMap()))
        val mixedUp = Export(days = mapOf("2026-06-01" to DayRecord("2026-06-02")), journal = emptyMap())
        assertEquals(emptyMap(), mixedUp.mergedInto(emptyMap(), emptyMap()).days)
    }

    /** 479 and 479.0 are the same number to every JSON reader, but not to a string comparison. */
    private fun normalized(element: JsonElement): JsonElement = when (element) {
        is JsonObject -> JsonObject(element.mapValues { normalized(it.value) })
        is JsonArray -> JsonArray(element.map(::normalized))
        is JsonPrimitive -> if (element.isString) element else element.doubleOrNull?.let(::JsonPrimitive) ?: element
    }
}
