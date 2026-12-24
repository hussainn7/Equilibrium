package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.runtime.Immutable
import com.hussainn7.equilibrium.core.engine.BalanceEngine
import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.engine.Brief
import com.hussainn7.equilibrium.core.engine.BriefEngine
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.ui.design.VialReading
import com.hussainn7.equilibrium.ui.shell.AppState

/** Everything Today shows about one day, worked out once when the day or its data changes. */
@Immutable
class DayPage private constructor(
    val key: String,
    val isToday: Boolean,
    val isEvening: Boolean,
    /** Null when nothing has arrived for the day yet. */
    val day: DaySummary?,
    val brief: Brief,
    val reading: VialReading,
    val usualRecovery: ClosedFloatingPointRange<Double>?,
    /** Seven days ending with this one, oldest first. */
    val week: List<WeekDay>,
    /** The nearest days with data on either side. */
    val before: String?,
    val after: String?,
) {
    class WeekDay(val key: String, val day: DaySummary?) {
        val reading: VialReading = day?.let(VialReading::of) ?: VialReading.Empty
    }

    /** Last night may still arrive. By the evening it won't. */
    val isWaiting: Boolean get() = isToday && !isEvening

    /** What to do with the rest of the day, unless it only repeats the range on the vial. */
    val action: String?
        get() {
            val action = brief.action ?: return null
            if (day == null || !isExplainable) return null
            val repeats = !isEvening && day.balance.state == BalanceState.ROOM && day.flagged.isEmpty()
            return action.takeUnless { repeats }
        }

    /** A model may word the reason once there is something to explain. */
    val isExplainable: Boolean get() = day?.recovery?.isCalibrating == false

    companion object {
        /** @param hour of the day right now, 0 to 23. */
        fun of(app: AppState, key: String, hour: Int): DayPage {
            val isToday = key == app.today
            val isEvening = isToday && hour >= BriefEngine.EVENING_HOUR
            val day = app.summary(key)
            val before = app.summaries.keys.filter { it < key }.maxOrNull()
            return DayPage(
                key = key,
                isToday = isToday,
                isEvening = isEvening,
                day = day,
                brief = when {
                    app.hasData -> day?.let { brief(it, isToday, isEvening, hour, app.settings.hideScores) } ?: missing(isToday, isEvening)
                    app.sync.isSyncing -> Brief("Reading your days", "The first time takes a minute.")
                    else -> Brief("Nothing here yet", "Wear your band for a night. Your first day shows up here after it syncs.")
                },
                reading = day?.let(VialReading::of) ?: VialReading.Empty.copy(
                    typical = before?.let(app::summary)?.balance?.typicalLoad ?: BalanceEngine.DEFAULT_TYPICAL_LOAD,
                ),
                usualRecovery = app.usual(key) { it.recovery?.score?.toDouble() },
                week = DayKey.last(7, key).map { WeekDay(it, app.summary(it)) },
                before = before,
                after = if (isToday) null else app.summaries.keys.filter { it > key }.minOrNull() ?: app.today,
            )
        }

        private fun brief(day: DaySummary, isToday: Boolean, isEvening: Boolean, hour: Int, hidesScores: Boolean): Brief =
            if (isEvening && !day.hasNight) {
                Brief("No night recorded", "So there is no recovery and no range today. Your load still counts.")
            } else {
                BriefEngine.brief(day, isToday, hour, hidesScores)
            }

        /** For days the engine knows nothing about. */
        private fun missing(isToday: Boolean, isEvening: Boolean): Brief = when {
            !isToday -> Brief("No data", "Your band sent nothing for this day.")
            isEvening -> Brief("No data yet today", "Your day shows up here once your band has synced.")
            else -> Brief("Waiting for last night", "Your day starts here once your band has synced.")
        }
    }
}
