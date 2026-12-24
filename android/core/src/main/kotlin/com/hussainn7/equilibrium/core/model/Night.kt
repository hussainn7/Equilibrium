package com.hussainn7.equilibrium.core.model

import kotlinx.serialization.Serializable

/** A night in equal steps, small enough for a widget. */
@Serializable
data class Night(
    val start: IsoInstant,
    val end: IsoInstant,
    /** One letter per two minutes: a, l, d, r, u. */
    val track: String,
) {
    val minutes: Double get() = track.length * STEP

    /** Older bands and some apps only say "asleep". */
    val hasStages: Boolean get() = track.any { it == 'd' || it == 'r' }

    /** The most common stage in each of [count] equal parts. */
    fun parts(count: Int): List<SleepStage> {
        if (count <= 0 || track.isEmpty()) return emptyList()
        return List(count) { i ->
            val from = i * track.length / count
            val to = maxOf(from + 1, (i + 1) * track.length / count).coerceAtMost(track.length)
            val tally = track.substring(from, to).groupingBy { it }.eachCount()
            val top = tally.maxWithOrNull(compareBy({ it.value }, { it.key }))?.key
            stages[top] ?: SleepStage.UNKNOWN
        }
    }

    companion object {
        const val STEP = 2.0
        private val letters = mapOf(
            SleepStage.AWAKE to 'a', SleepStage.LIGHT to 'l', SleepStage.DEEP to 'd', SleepStage.REM to 'r', SleepStage.UNKNOWN to 'u',
        )
        private val stages = letters.entries.associate { it.value to it.key }

        fun of(session: SleepSession): Night {
            val count = maxOf(1, (session.minutesInBed / STEP).toInt())
            val spans = session.stages.sortedBy { it.start }
            var index = 0
            val track = String(CharArray(count) { i ->
                val time = session.start.plusSeconds(((i + 0.5) * STEP * 60).toLong())
                while (index < spans.size && spans[index].end <= time) index++
                val span = spans.getOrNull(index)
                if (span != null && span.start <= time) letters.getValue(span.stage) else 'u'
            })
            return Night(session.start, session.end, track)
        }
    }
}
