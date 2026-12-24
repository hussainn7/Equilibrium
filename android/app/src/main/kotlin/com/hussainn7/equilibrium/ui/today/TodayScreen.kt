package com.hussainn7.equilibrium.ui.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.data.AppProblem
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.tick
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalDay
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.LocalRepository
import com.hussainn7.equilibrium.ui.shell.page
import com.hussainn7.equilibrium.ui.shell.rememberNow
import com.hussainn7.equilibrium.ui.today.day.ActionPart
import com.hussainn7.equilibrium.ui.today.day.AskRow
import com.hussainn7.equilibrium.ui.today.day.DayHeader
import com.hussainn7.equilibrium.ui.today.day.DayPage
import com.hussainn7.equilibrium.ui.today.day.DayPicker
import com.hussainn7.equilibrium.ui.today.day.DayTop
import com.hussainn7.equilibrium.ui.today.day.DemoNotice
import com.hussainn7.equilibrium.ui.today.day.EditToday
import com.hussainn7.equilibrium.ui.today.day.FirstSteps
import com.hussainn7.equilibrium.ui.today.day.HeartPart
import com.hussainn7.equilibrium.ui.today.day.NightPart
import com.hussainn7.equilibrium.ui.today.day.ProblemNotice
import com.hussainn7.equilibrium.ui.today.day.QuestionPart
import com.hussainn7.equilibrium.ui.today.day.ThreeValues
import com.hussainn7.equilibrium.ui.today.day.TodayLayout
import com.hussainn7.equilibrium.ui.today.day.TodayPart
import com.hussainn7.equilibrium.ui.today.day.VitalsRow
import com.hussainn7.equilibrium.ui.today.day.WeekPart
import com.hussainn7.equilibrium.ui.today.day.keepingUnits
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** The day in one look: the verdict, the vial and three values, then the parts people chose. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen() {
    val app = LocalApp.current
    val repository = LocalRepository.current
    val days = LocalDay.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val now by rememberNow()
    val key = days.day(app.today)
    val page = rememberPage(key, now)
    var isPicking by rememberSaveable { mutableStateOf(false) }
    var isEditing by rememberSaveable { mutableStateOf(false) }

    fun select(day: String) {
        if (day == key) return
        days.select(day, app.today)
        view.tick()
    }

    // Someone looking at the app at midnight gets the new day.
    LaunchedEffect(DayKey.of(now)) { if (DayKey.of(now) != app.today) repository.refresh() }
    ScrollsUpWhenReselected(isScrolled = { scroll.value > 0 }, scrollUp = { scroll.animateScrollTo(0) }, backToToday = { select(app.today) })

    var isRefreshing by remember { mutableStateOf(false) }
    val pull = rememberPullToRefreshState()
    val isScrolled by remember { derivedStateOf { scroll.value > view.resources.displayMetrics.density * 4 } }
    Column(Modifier.fillMaxSize()) {
        DayHeader(
            key, isStale = app.isStale(now), isScrolled, pull = { if (isRefreshing) 0f else pull.distanceFraction },
            onPick = { isPicking = true }, onToday = { select(app.today) },
        )
        // The page gives way a little under the finger; letting go puts it back while the data arrives.
        val give by animateFloatAsState(if (isRefreshing) 0f else 1f, tween(200), label = "give")
        PullToRefreshBox(
            isRefreshing,
            onRefresh = {
                isRefreshing = true
                scope.launch {
                    repository.sync().join()
                    // Long enough to see that something happened, also when there was nothing to fetch.
                    delay(300)
                    isRefreshing = false
                }
            },
            Modifier.weight(1f), pull, indicator = {},
        ) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).graphicsLayer { translationY = pull.distanceFraction * give * 28.dp.toPx() }) {
                Column(Modifier.page()) {
                    Content(page, now, ::select, onEdit = { isEditing = true }) { day ->
                        scope.launch { scroll.animateScrollTo(0, tween(300)) }
                        select(day)
                    }
                }
            }
        }
    }

    if (isPicking) DayPicker(key, ::select) { isPicking = false }
    if (isEditing) {
        EditToday(TodayLayout.of(app.settings.todayLayout), { layout -> repository.updateSettings { it.copy(todayLayout = layout.stored) } }) {
            isEditing = false
        }
    }
}

@Composable
private fun rememberPage(key: String, now: Instant): DayPage {
    val app = LocalApp.current
    val hour = now.atZone(ZoneId.systemDefault()).hour
    val isReading = app.sync.isSyncing && !app.hasData
    return remember(app.summaries, app.today, key, hour, isReading) { DayPage.of(app, key, hour) }
}

/** The open tab was tapped again: up first, then back to today. */
@Composable
private fun ScrollsUpWhenReselected(isScrolled: () -> Boolean, scrollUp: suspend () -> Unit, backToToday: () -> Unit) {
    val count = LocalNavigator.current.reselected
    var seen by remember { mutableIntStateOf(count) }
    LaunchedEffect(count) {
        if (count == seen) return@LaunchedEffect
        seen = count
        if (isScrolled()) scrollUp() else backToToday()
    }
}

/** @param onJump goes to a day from further down the page. */
@Composable
private fun Content(page: DayPage, now: Instant, onSelect: (String) -> Unit, onEdit: () -> Unit, onJump: (String) -> Unit) {
    val app = LocalApp.current
    FadingProblem(app.problem)
    DayTop(page, isStale = app.isStale(now), onSelect)
    if (!app.hasData) {
        FirstSteps()
        return
    }
    ThreeValues(page)
    EngravedRule()
    page.action?.let { ActionPart(it.keepingUnits) }
    if (app.settings.isDemo) DemoNotice()
    val layout = remember(app.settings.todayLayout) { TodayLayout.of(app.settings.todayLayout) }
    for (part in layout.shown) {
        when (part) {
            TodayPart.VITALS -> VitalsRow(page)
            TodayPart.HEART -> HeartPart(page, now)
            TodayPart.NIGHT -> NightPart(page)
            TodayPart.WEEK -> WeekPart(page, showsNumbers = !app.settings.hideScores, onJump)
            TodayPart.QUESTION -> if (page.isEvening) QuestionPart(page.key)
            TodayPart.ASK -> AskRow(page)
        }
    }
    Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) { QuietButton("Edit Today", onEdit) }
}

/** Keeps the words while the notice closes. */
@Composable
private fun FadingProblem(problem: AppProblem?) {
    var last by remember { mutableStateOf(problem) }
    if (problem != null) last = problem
    AnimatedVisibility(problem != null) { last?.let { ProblemNotice(it) } }
}
