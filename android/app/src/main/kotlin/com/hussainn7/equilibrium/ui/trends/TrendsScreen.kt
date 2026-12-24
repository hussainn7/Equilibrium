package com.hussainn7.equilibrium.ui.trends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.engine.FactorEffect
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.LineRow
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Segments
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.shell.Kept
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.ScrollsToTop
import com.hussainn7.equilibrium.ui.shell.Sheet
import com.hussainn7.equilibrium.ui.shell.page
import kotlinx.coroutines.launch
import kotlin.math.abs

/** @param effects what notes did to recovery, clearest first. */
private class Reading(val history: TrendHistory, val effects: List<FactorEffect>)

private val kept = Kept { app ->
    Reading(TrendHistory.of(app.summaries, app.today), app.factorEffects.sortedByDescending { abs(it.delta) })
}

@Composable
fun TrendsScreen() {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val reading = kept.current()
    val showsScores = !app.settings.hideScores
    var metric by rememberSaveable { mutableStateOf(TrendMetric.BALANCE) }
    var period by rememberSaveable { mutableStateOf(TrendPeriod.WEEK) }
    var comparison by rememberSaveable { mutableStateOf<TrendMeasure?>(null) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    ScrollsToTop(scroll)

    Column(Modifier.fillMaxSize()) {
        MetricStrip(metric) {
            if (it == metric) return@MetricStrip
            metric = it
            comparison = null
            // Another value is another page, so it starts with its sentence.
            scope.launch { scroll.scrollTo(0) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            if (reading == null) return@Column
            val page = remember(reading, metric, period, comparison, showsScores) {
                TrendPage(metric, period, comparison, reading.history, showsScores)
            }
            Column(Modifier.page()) {
                Main(page) { period = it }
                if (page.hasChart && page.comparisons.isNotEmpty()) {
                    CompareRow(page.comparisons, page.comparison) { comparison = it }
                    EngravedRule()
                }
                if (metric == TrendMetric.BALANCE || metric == TrendMetric.RECOVERY) {
                    FromYourNotes(reading.effects.take(4), showsScores)
                    LineRow(if (reading.effects.isEmpty()) "Add a note" else "All your notes", { navigator.sheet = Sheet.Notes(app.today) })
                    EngravedRule()
                }
                LineRow("Ask about your trends", { navigator.sheet = Sheet.Ask(app.today, Sheet.Topic.TRENDS) }) {
                    Icon(IconKind.ASK, color = palette.ink2)
                }
            }
        }
    }
}

@Composable
private fun Main(page: TrendPage, onPeriod: (TrendPeriod) -> Unit) {
    // Charts looked at before have grown in already.
    val charts = rememberSaveableStateHolder()
    Column(Modifier.fillMaxWidth().padding(start = margin, end = margin, top = 20.dp, bottom = 26.dp)) {
        Segments(TrendPeriod.entries.map { it to it.label }, page.period, onPeriod)
        Column(Modifier.padding(top = 24.dp), Arrangement.spacedBy(10.dp)) {
            Text(page.story.headline, Role.VALUE, Modifier.semantics { heading() })
            if (page.story.detail != null) Text(page.story.detail, Role.REASON)
        }
        if (page.hasChart) {
            key(page.metric) { charts.SaveableStateProvider(page.metric) { TrendCharts(page, Modifier.padding(top = 32.dp)) } }
        }
    }
    EngravedRule()
}
