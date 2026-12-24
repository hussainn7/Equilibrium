package com.hussainn7.equilibrium.ui.settings.data

import com.hussainn7.equilibrium.core.data.SyncLogEntry
import com.hussainn7.equilibrium.core.data.SyncMetric
import com.hussainn7.equilibrium.core.data.SyncProgress
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.data.DataSource
import com.hussainn7.equilibrium.ui.shell.AppState
import com.hussainn7.equilibrium.ui.shell.DayLabel
import java.time.Instant

val DataSource.label: String
    get() = when (this) {
        DataSource.NONE -> "Not connected"
        DataSource.DEMO -> "Demo data"
        DataSource.HEALTH_CONNECT -> "Health Connect"
    }

/** A name of its own, as in a list. */
val SyncMetric.title: String get() = if (this == SyncMetric.HRV) "Heart rate variability" else label

/** "resting heart rate", but "HRV" and "VO₂ max". */
val SyncMetric.midSentence: String
    get() = when (this) {
        SyncMetric.HRV -> label
        SyncMetric.VO2_MAX -> label.replace(' ', '\u00A0')
        else -> label.lowercase()
    }

/** "synced at 07:10", or what is in the way. */
fun AppState.syncWords(): String? = when {
    settings.isDemo -> "a made-up person"
    !settings.isConnected -> null
    sync.isSyncing -> "syncing"
    problem != null -> "needs a look"
    else -> sync.lastSync?.let { "synced ${moment(it, today)}" } ?: "not synced yet"
}

/** "at 07:10", "yesterday at 21:03" or "Tue 22 Dec at 21:03". */
fun moment(time: Instant, today: String): String {
    val day = DayKey.of(time)
    val clock = "at ${DayLabel.time(time)}"
    return if (day == today) clock else "${midSentence(day, today)} $clock"
}

/** "yesterday", but "Tue 22 Dec". */
fun midSentence(day: String, today: String): String =
    DayLabel.short(day, today).let { if (it == "Today" || it == "Yesterday") it.lowercase() else it }

/** "4 of 12 kinds of data read. Last in: sleep". */
fun progressWords(progress: SyncProgress?): String {
    if (progress == null || progress.done == 0) return "Starting"
    val latest = progress.latest?.let { ". Last in: ${it.midSentence}" }.orEmpty()
    return "${progress.done} of ${progress.total} kinds of data read$latest"
}

/** On how many days there is some, and since when no more. */
fun amount(kind: FoundData.Kind, today: String, isShared: Boolean): String {
    val latest = kind.latest ?: return if (isShared) "none yet" else "not shared"
    val unit = if (kind.metric in overnight) "night" else "day"
    val count = "${kind.days} ${if (kind.days == 1) unit else "${unit}s"}"
    val age = DayKey.distance(latest, today) ?: 0
    return when {
        !isShared -> "$count, no longer shared"
        // A kind that stopped arriving is worth knowing about. Nobody works out every day.
        kind.metric != SyncMetric.WORKOUTS && age > 2 -> "$count, last on ${DayLabel.dated(latest)}"
        else -> count
    }
}

private val overnight = setOf(
    SyncMetric.SLEEP, SyncMetric.HRV, SyncMetric.RESTING_HR, SyncMetric.RESPIRATORY_RATE, SyncMetric.SPO2, SyncMetric.SKIN_TEMP,
)

/** How one kind of data fared in the last sync. */
fun outcome(entry: SyncLogEntry): String = when (entry.outcome) {
    SyncLogEntry.Outcome.LOADED -> if (entry.days == 1) "1 day read" else "${entry.days} days read"
    SyncLogEntry.Outcome.EMPTY -> "nothing there"
    SyncLogEntry.Outcome.NOT_SHARED -> "not shared"
    SyncLogEntry.Outcome.FAILED -> "didn’t load"
}

/** What it means that some kinds were left out; null when nothing important is missing. */
fun refusedWords(refused: List<SyncMetric>): String? {
    if (refused.isEmpty()) return null
    val names = refused.map { it.midSentence }
    val list = if (names.size == 1) names.single() else "${names.dropLast(1).joinToString(", ")} and ${names.last()}"
    val meaning = when {
        SyncMetric.SLEEP in refused -> " Without sleep there is no recovery and no range for the day."
        SyncMetric.HEART_RATE in refused -> " Without heart rate there is no load."
        else -> " The scores work without ${if (names.size == 1) "it" else "them"}, only less exactly."
    }
    return "Equilibrium can’t read ${if (names.size == 1) "your " else ""}$list.$meaning"
}
