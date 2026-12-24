package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.engine.Words
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.minutesBetween
import com.hussainn7.equilibrium.ui.charts.ChartReading
import com.hussainn7.equilibrium.ui.charts.ChartTitle
import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.design.ChartKey
import com.hussainn7.equilibrium.ui.design.KeyMark
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.shell.DayLabel
import com.hussainn7.equilibrium.ui.shell.LocalApp
import java.time.Instant

/** "Today so far": the heart through the day. */
@Composable
fun HeartPart(page: DayPage, now: Instant) {
    val record = page.day?.record ?: return
    val title = if (page.isToday) "Today so far" else "That day"
    if (record.hrSamples.isEmpty()) {
        Part(title, trailing = workoutCount(record.workouts.size, page)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (page.isToday) "No heart rate yet today." else "No heart rate was kept for this day.", Role.ROW, color = palette.ink2)
                for (workout in record.workouts) Text(workout.line, Role.ROW)
            }
        }
        return
    }

    val midnight = remember(page.key) { DayKey.startOfDay(page.key) ?: now }
    val heart = rememberHeart(record)
    val workouts = remember(record, heart) { HeartWorkout.all(record.workouts, midnight, heart) }
    var cursor by remember(page.key) { mutableStateOf<Float?>(null) }
    Part {
        ChartTitle(
            title, idle = workoutCount(workouts.size, page), widest = "142–158 bpm", widestDay = DayLabel.time(midnight.plusSeconds(22 * 3600 + 50 * 60)),
        ) { cursor?.let { heart.reading(it, midnight) } }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            HeartChart(
                heart, workouts, now = if (page.isToday) minutesBetween(midnight, now) else null, cursor = { cursor }, onCursor = { cursor = it },
                modifier = Modifier.clearAndSetSemantics { contentDescription = "Heart rate through the day. ${spoken(heart, record)}" },
            )
            ChartKey(
                *listOfNotNull(
                    KeyMark.LINES to "Heart rate, bpm",
                    if (heart.usual != null) KeyMark.BAND to "Your usual" else null,
                    if (workouts.isNotEmpty()) KeyMark.BRACKET to "Workout" else null,
                ).toTypedArray(),
            )
            val note = gap(heart, page, midnight, now)
                ?: "Learning your usual. It joins the chart after a few more days.".takeIf { heart !== HeartDay.Empty && heart.usual == null }
            if (note != null) Text(note, Role.AXIS, color = palette.ink2)
        }
    }
}

/** The scale is there from the start, so nothing moves when the lines arrive. */
@Composable
private fun rememberHeart(record: DayRecord): HeartDay {
    val app = LocalApp.current
    val history = remember(app.summaries, record.date) { app.history(record.date, 28).map { it.record } }
    var heart by remember(record, history) { mutableStateOf(HeartDays.ready(record, history) ?: HeartDay.Empty) }
    LaunchedEffect(record, history) { heart = HeartDays.day(record, history) }
    return heart
}

private fun workoutCount(count: Int, page: DayPage): String = when (count) {
    0 -> if (page.isWaiting) "No workouts yet" else "No workouts"
    1 -> "One workout"
    else -> "${Words.number(count).replaceFirstChar(Char::uppercaseChar)} workouts"
}

/** "17:40" and "142–158 bpm". */
private fun HeartDay.reading(position: Float, midnight: Instant): ChartReading {
    val i = index(position)
    val time = DayLabel.time(midnight.plusSeconds(i * STEP_SECONDS))
    val line = lines[i] ?: return ChartReading(time, "no data")
    val low = Say.whole(line.low)
    val high = Say.whole(line.high)
    return ChartReading(time, if (low == high) "$low bpm" else "$low–$high bpm")
}

private const val STEP_SECONDS = HeartDay.STEP * 60L

/** Says so when the band has been quiet for hours. */
private fun gap(heart: HeartDay, page: DayPage, midnight: Instant, now: Instant): String? {
    val last = heart.lastMinute ?: return null
    if (!page.isToday || minutesBetween(midnight, now) - last <= 180) return null
    return "No heart rate since ${DayLabel.time(midnight.plusSeconds((last * 60).toLong()))}."
}

private fun spoken(heart: HeartDay, record: DayRecord): String {
    val low = heart.lowest ?: return ""
    val high = heart.peak ?: return ""
    val workouts = record.workouts.joinToString(" ") { it.line }.ifEmpty { "No workouts." }
    return "From ${Say.whole(low)} to ${Say.whole(high)} beats per minute. $workouts"
}
