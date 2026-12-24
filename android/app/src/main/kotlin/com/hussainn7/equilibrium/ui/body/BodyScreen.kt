package com.hussainn7.equilibrium.ui.body

import android.icu.util.Calendar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.engine.VitalReading
import com.hussainn7.equilibrium.core.engine.Words
import com.hussainn7.equilibrium.ui.charts.DetailHead
import com.hussainn7.equilibrium.ui.design.ChartKey
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.KeyMark
import com.hussainn7.equilibrium.ui.design.LargestText
import com.hussainn7.equilibrium.ui.design.LineRow
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.VitalsGlyph
import com.hussainn7.equilibrium.ui.design.deviation
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.shell.Kept
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Route
import com.hussainn7.equilibrium.ui.shell.ScrollsToTop
import com.hussainn7.equilibrium.ui.shell.page
import com.hussainn7.equilibrium.ui.today.night.words
import com.hussainn7.equilibrium.ui.trends.TrendHistory
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

private val kept = Kept { app ->
    BodyStory(TrendHistory.of(app.summaries, app.today), app.summaries, app.journal, weekend())
}

/** Friday and Saturday in some regions. */
private fun weekend(): (LocalDate) -> Boolean {
    val calendar = Calendar.getInstance()
    return { day -> calendar.isWeekend(Date.from(day.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant())) }
}

/** What changes over weeks rather than days: a page to look things up on. */
@Composable
fun BodyScreen() {
    val app = LocalApp.current
    val story = kept.current()
    val scroll = rememberScrollState()
    ScrollsToTop(scroll)

    Column(Modifier.fillMaxSize()) {
        LargestText(1.5f) {
            Box(Modifier.statusBarsPadding().page().defaultMinSize(minHeight = 48.dp).padding(horizontal = margin), Alignment.CenterStart) {
                Text("Body", Role.ROW, Modifier.semantics { heading() }, weight = 600)
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            if (story == null) return@Column
            Column(Modifier.page()) {
                DetailHead(story.lead.headline, story.lead.detail)
                OverMonths(story)
                val vitals = app.summary(app.today)?.vitals.orEmpty().filter { it.value != null }
                if (vitals.isNotEmpty()) VitalsRow(vitals)
                if (story.hours != null) HoursPart(story.hours)
                if (story.sessions.isNotEmpty()) WorkoutList(story.sessions, story.recentSessions)
                if (story.notes.isNotEmpty()) NotesHistory(story.notes)
                Text(app.settings.source.words, Role.LABEL, Modifier.padding(horizontal = margin, vertical = 24.dp), color = palette.ink2)
            }
        }
    }
}

/** @param vitals those that were measured. */
@Composable
private fun VitalsRow(vitals: List<VitalReading>) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    LineRow("Vitals last night", { navigator.open(Route.Vitals(app.today)) }, detail = Words.vitals(vitals)) {
        if (vitals.any { it.deviation != null }) VitalsGlyph(vitals.map { it.deviation })
    }
    EngravedRule()
}

@Composable
private fun HoursPart(hours: WeekHours) {
    Part("Your hours", trailing = "Last 60 days") {
        Text(hours.sentence, Role.REASON)
        WeekHoursChart(hours)
        ChartKey(KeyMark.BED_TO_WAKE to "Average night", KeyMark.BAND to "Where most nights fall")
    }
}
