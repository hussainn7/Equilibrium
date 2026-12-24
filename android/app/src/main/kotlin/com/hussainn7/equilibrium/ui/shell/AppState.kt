package com.hussainn7.equilibrium.ui.shell

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.staticCompositionLocalOf
import com.hussainn7.equilibrium.core.ai.DailyContext
import com.hussainn7.equilibrium.core.ai.DailyContextBuilder
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.FactorEffect
import com.hussainn7.equilibrium.core.engine.JournalEngine
import com.hussainn7.equilibrium.core.engine.Stats
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.JournalEntry
import com.hussainn7.equilibrium.data.AppClock
import com.hussainn7.equilibrium.data.AppProblem
import com.hussainn7.equilibrium.data.AppRepository
import com.hussainn7.equilibrium.data.Settings
import com.hussainn7.equilibrium.data.SyncState
import java.time.Duration
import java.time.Instant

/** Everything the repository knows, as of one frame, with the questions screens ask of it. */
@Stable
data class AppState(
    val settings: Settings,
    val summaries: Map<String, DaySummary>,
    val journal: Map<String, JournalEntry>,
    val sync: SyncState,
    val problem: AppProblem?,
    val today: String,
) {
    val hasData: Boolean get() = summaries.isNotEmpty()

    fun summary(key: String): DaySummary? = summaries[key]

    /** Old enough that Today says so. */
    fun isStale(now: Instant = AppClock.now()): Boolean =
        !settings.isDemo && hasData && (sync.lastSync == null || Duration.between(sync.lastSync, now) > Duration.ofHours(6))

    /** Days before [key], oldest first. */
    fun history(key: String, count: Int = 35): List<DaySummary> =
        DayKey.last(count, DayKey.addDays(key, -1)).mapNotNull(summaries::get)

    /** One value per day, oldest first; null where there is none. */
    fun series(count: Int, endingAt: String = today, value: (DaySummary) -> Double?): List<Pair<String, Double?>> =
        DayKey.last(count, endingAt).map { it to summaries[it]?.let(value) }

    /** Where this value fell on most of the 30 days before [key]. */
    fun usual(key: String, value: (DaySummary) -> Double?): ClosedFloatingPointRange<Double>? =
        Stats.usualRange(history(key, 30).mapNotNull(value))

    val factorEffects: List<FactorEffect> by lazy {
        JournalEngine.effects(journal, summaries.mapNotNull { (key, day) -> day.recovery?.let { key to it.score } }.toMap())
    }

    /** What a language model gets to know about a day. */
    fun context(key: String): DailyContext? =
        summary(key)?.let {
            DailyContextBuilder.build(it, history(key), journal[key]?.factors.orEmpty(), factorEffects, settings.hideScores)
        }
}

/** Which day Today shows. Null follows the calendar. */
@Stable
class DaySelection(day: String? = null) {
    private var picked by mutableStateOf(day)

    fun day(today: String): String = picked ?: today

    fun select(day: String, today: String) {
        picked = day.takeIf { it != today }
    }

    companion object {
        /** Keeps the day when the phone is turned. */
        val Saver = Saver<DaySelection, String>(save = { it.picked.orEmpty() }, restore = { DaySelection(it.ifEmpty { null }) })
    }
}

/** Changes often while syncing, so only what reads it is worked out again. */
val LocalApp = compositionLocalOf<AppState> { error("No app state") }
val LocalRepository = staticCompositionLocalOf<AppRepository> { error("No repository") }
val LocalDay = staticCompositionLocalOf { DaySelection() }
