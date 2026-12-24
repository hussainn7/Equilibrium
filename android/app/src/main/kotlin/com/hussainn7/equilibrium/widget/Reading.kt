package com.hussainn7.equilibrium.widget

import com.hussainn7.equilibrium.core.data.Snapshot
import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.engine.Baseline
import com.hussainn7.equilibrium.core.engine.BriefEngine
import com.hussainn7.equilibrium.core.engine.Words
import com.hussainn7.equilibrium.core.engine.Zone
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.Night
import com.hussainn7.equilibrium.core.model.rounded
import com.hussainn7.equilibrium.ui.design.BalanceScale
import com.hussainn7.equilibrium.ui.design.VialReading
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import kotlin.math.roundToInt

/** What a widget can say at one moment. Works out what an older snapshot still tells. */
class Reading(private val snapshot: Snapshot?, private val now: Instant, private val clock: Clock) {
    private val day = DayKey.of(now, clock.zone)

    /** Its range and verdict no longer apply. The demo never gets old. */
    private val isFromEarlierDay = snapshot != null && !snapshot.isDemo && snapshot.date < day

    val isStale = snapshot != null && !snapshot.isDemo && Duration.between(snapshot.updatedAt, now) > STALE_AFTER

    /** Today's snapshot, or null when there is none or it is from another day. */
    private val today = snapshot?.takeUnless { isFromEarlierDay }
    private val hidesScores = snapshot?.hidesScores == true

    val isConnected: Boolean get() = snapshot != null

    /** A night can still arrive all morning. After that it is missing. */
    private val missingNight = if (now.atZone(clock.zone).toLocalTime() < NOON) WAITING else "No sleep recorded"

    val headline: String = when {
        snapshot == null -> NOT_CONNECTED
        today == null -> WAITING
        today.state == BalanceState.UNKNOWN && today.sleptMinutes == null -> missingNight
        else -> today.headline
    }

    /** When the data is from. Always printed, so nobody mistakes old for new. */
    val time: String = when {
        snapshot == null -> ""
        snapshot.isDemo -> "Demo"
        Duration.between(snapshot.updatedAt, now) > Duration.ofDays(6) -> clock.date(snapshot.updatedAt)
        DayKey.of(snapshot.updatedAt, clock.zone) != day -> clock.weekdayAndTime(snapshot.updatedAt)
        isStale -> "as of ${clock.time(snapshot.updatedAt)}"
        else -> clock.time(snapshot.updatedAt)
    }

    // Balance

    val vial: VialReading = if (today == null) {
        VialReading.Empty
    } else {
        VialReading(
            load = today.load.rounded(), low = today.targetLow.rounded(), high = today.targetHigh.rounded(), typical = today.typicalLoad,
            state = when {
                today.state == BalanceState.UNKNOWN -> VialReading.State.UNKNOWN
                today.learningNight != null -> VialReading.State.LEARNING
                else -> VialReading.State.KNOWN
            },
        )
    }

    /** "40–58", "Night 3 of 5", or what is missing. */
    val range: String = when {
        today == null -> ""
        vial.state == VialReading.State.UNKNOWN -> "No range"
        today.learningNight != null -> "Night ${today.learningNight} of ${Baseline.RELIABLE_COUNT}"
        hidesScores -> "$loadWord load"
        else -> "${today.targetLow.roundToInt()}–${today.targetHigh.roundToInt()}"
    }

    // The three values

    val recovery: String = when (val score = today?.recovery) {
        null -> NOTHING
        else -> if (!hidesScores) "$score" else when (Zone.of(score.toDouble())) {
            Zone.HIGH -> "High"
            Zone.MEDIUM -> "Medium"
            Zone.LOW -> "Low"
        }
    }

    val slept: Double? = today?.sleptMinutes

    val load: String = if (today == null) NOTHING else if (hidesScores) loadWord else "${today.load.roundToInt()}"

    /** Where the bubble is, in the words under the vial on Today. */
    private val loadWord: String
        get() {
            val position = BalanceScale(vial.typical).position(vial.load ?: 0.0)
            return if (position < 0.35f) "Light" else if (position < 0.65f) "Typical" else "Hard"
        }

    // Sleep

    val night: Night? = today?.night

    val sleepVerdict: String = when {
        snapshot == null -> NOT_CONNECTED
        today == null -> WAITING
        slept == null -> missingNight
        else -> Words.sleep(slept, today.needMinutes).replaceFirstChar(Char::uppercaseChar)
    }

    /** "23:12" and "07:04". */
    val bedAndWake: Pair<String, String>? = night?.let { clock.time(it.start) to clock.time(it.end) }

    // Week

    class Day(val name: String, val vial: VialReading, val word: String, val isToday: Boolean)

    val week: List<Day> = snapshot?.week.orEmpty().map { point ->
        val isToday = if (snapshot?.isDemo == true) point.date == snapshot.date else point.date == day
        val low = point.low
        val high = point.high
        Day(
            name = DayKey.date(point.date)?.let(clock::weekday).orEmpty(),
            vial = VialReading(
                load = point.load?.rounded(), low = low?.rounded() ?: 0.0, high = high?.rounded() ?: 0.0, typical = snapshot?.typicalLoad ?: 0.0,
                state = if (low == null || high == null) VialReading.State.UNKNOWN else VialReading.State.KNOWN,
            ),
            word = if (point.load == null) NOTHING else Words.day(point.state, isToday),
            isToday = isToday,
        )
    }

    /** What to do tonight, or how to read the rows. */
    val footer: String = when (val need = today?.nextNeedMinutes) {
        null -> "Dotted line: a typical day"
        else -> "Aim for ${BriefEngine.duration((need / 5).roundToInt() * 5.0)} of sleep tonight"
    }

    // For TalkBack

    private val spokenTime = if (snapshot == null || snapshot.isDemo) time else "Data from ${time.removePrefix("as of ")}"

    val spokenBalance: String = spoken(
        "Balance", headline,
        when {
            today == null -> null
            !hidesScores -> vial.spoken()
            vial.state == VialReading.State.UNKNOWN -> "No range today"
            today.state == BalanceState.OVER -> "Load is above today’s range"
            today.state == BalanceState.BALANCED -> "Load is inside today’s range"
            else -> "Load is below today’s range"
        },
        spokenTime,
    )

    val spokenSleep: String = spoken(
        "Sleep", slept?.let(BriefEngine::duration), sleepVerdict,
        bedAndWake?.let { (bed, wake) -> "From $bed to $wake" }, spokenTime.takeIf { slept == null || isStale },
    )

    val spokenRecovery: String = if (recovery == NOTHING) "No recovery yet" else "Recovery $recovery"
    val spokenLoad: String = if (load == NOTHING) "No load yet" else "Load $load"

    val spokenWeek: String = spoken(
        "Week", headline,
        week.filter { it.word != NOTHING }.joinToString(", ") { "${it.name} ${it.word.lowercase()}" }.ifEmpty { null },
        footer.takeIf { today?.nextNeedMinutes != null }, spokenTime,
    )

    private fun spoken(vararg parts: String?): String =
        parts.filterNot { it.isNullOrEmpty() }.joinToString(" ") { if (it!!.endsWith('.')) it else "$it." }

    /** When the widgets would say something else although no new data came. */
    val nextChange: Instant? = if (snapshot == null || snapshot.isDemo) {
        null
    } else {
        val date = now.atZone(clock.zone).toLocalDate()
        listOf(
            snapshot.updatedAt + STALE_AFTER + Duration.ofMinutes(1),
            date.atTime(NOON).atZone(clock.zone).toInstant(),
            date.plusDays(1).atStartOfDay(clock.zone).toInstant(),
        ).filter { it > now }.min()
    }

    companion object {
        const val NOTHING = "–"
        private const val WAITING = "Waiting for last night"
        private const val NOT_CONNECTED = "Open to connect"
        private val STALE_AFTER: Duration = Duration.ofHours(6)
        private val NOON: LocalTime = LocalTime.NOON
    }
}
