package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.runtime.Immutable
import com.hussainn7.equilibrium.core.engine.Stats
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.minutesBetween
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * A day of heart rate, small enough to draw.
 *
 * @param lines the lowest and highest value of every ten minutes from midnight, null without data.
 * @param lastMinute when the last value came in, in minutes from midnight.
 * @param usual null until there is a week to compare with.
 */
@Immutable
data class HeartDay(val lines: List<Line?>, val lastMinute: Double?, val usual: HeartBand?) {
    data class Line(val low: Double, val high: Double)

    val peak: Double? = lines.mapNotNull { it?.high }.maxOrNull()
    val lowest: Double? = lines.mapNotNull { it?.low }.minOrNull()

    /** @param position 0…1 along the day. */
    fun index(position: Float): Int = (position * lines.size).toInt().coerceIn(0, lines.lastIndex)

    companion object {
        const val STEP = 10

        /** Only the scale, for the moment before the values are there. */
        val Empty = HeartDay(List(1440 / STEP) { null }, null, null)

        fun of(record: DayRecord, usual: HeartBand?): HeartDay {
            val midnight = DayKey.startOfDay(record.date)
            val last = record.hrSamples.maxOfOrNull { it.t }
            return HeartDay(extremes(record, STEP), if (midnight != null && last != null) minutesBetween(midnight, last) else null, usual)
        }

        fun extremes(record: DayRecord, step: Int): List<Line?> {
            val lines = arrayOfNulls<Line>(1440 / step)
            val midnight = DayKey.startOfDay(record.date) ?: return lines.asList()
            for (sample in record.hrSamples) {
                val minute = minutesBetween(midnight, sample.t)
                if (minute < 0 || minute >= 1440) continue
                val i = (minute / step).toInt()
                val old = lines[i]
                lines[i] = if (old == null) Line(sample.bpm, sample.bpm) else Line(minOf(old.low, sample.bpm), maxOf(old.high, sample.bpm))
            }
            return lines.asList()
        }
    }
}

/**
 * Where your heart rate usually is at each time of day, from the days before.
 *
 * @param parts one entry per half hour; null where most days have no data.
 */
@Immutable
data class HeartBand(val parts: List<HeartDay.Line?>) {
    companion object {
        const val STEP = 30

        /** The middle of your last weeks: the 20th percentile of the lows to the 80th of the highs. */
        fun of(history: List<DayRecord>): HeartBand? {
            val days = history.filter { it.hrSamples.isNotEmpty() }.map { HeartDay.extremes(it, STEP) }
            if (days.size < 7) return null
            val raw = (0 until 1440 / STEP).map { i ->
                val known = days.mapNotNull { it[i] }
                val lows = Stats.usualRange(known.map { it.low })
                val highs = Stats.usualRange(known.map { it.high })
                if (lows == null || highs == null) null else HeartDay.Line(lows.start, highs.endInclusive)
            }
            return HeartBand(smooth(smooth(raw)))
        }

        /** A habit has soft edges, half hours do not. */
        private fun smooth(parts: List<HeartDay.Line?>): List<HeartDay.Line?> = parts.mapIndexed { i, here ->
            if (here == null) return@mapIndexed null
            val before = parts.getOrNull(i - 1) ?: here
            val after = parts.getOrNull(i + 1) ?: here
            HeartDay.Line((before.low + 2 * here.low + after.low) / 4, (before.high + 2 * here.high + after.high) / 4)
        }
    }
}

/**
 * Works out heart-rate days off the main thread. Keeps the last ones, so that a day that was
 * just open is there at once, and the usual bands, which need a month of samples each.
 */
object HeartDays {
    private data class Key(val day: String, val samples: Int, val earlier: Int)

    private val lock = Mutex()
    private val bands = object : LinkedHashMap<Key, HeartBand?>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<Key, HeartBand?>) = size > 40
    }

    @Volatile
    private var last: Pair<Key, HeartDay>? = null

    private fun key(record: DayRecord, history: List<DayRecord>) = Key(record.date, record.hrSamples.size, history.sumOf { it.hrSamples.size })

    /** What was worked out last, when it is the same day with the same data. */
    fun ready(record: DayRecord, history: List<DayRecord>): HeartDay? = last?.takeIf { it.first == key(record, history) }?.second

    /** @param history the days before, oldest first. */
    suspend fun day(record: DayRecord, history: List<DayRecord>): HeartDay = withContext(Dispatchers.Default) {
        val key = key(record, history)
        val band = lock.withLock {
            val known = key.copy(samples = 0)
            if (known in bands) bands[known] else HeartBand.of(history).also { bands[known] = it }
        }
        HeartDay.of(record, band).also { last = key to it }
    }
}
