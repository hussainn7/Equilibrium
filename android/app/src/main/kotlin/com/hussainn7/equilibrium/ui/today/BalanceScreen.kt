package com.hussainn7.equilibrium.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hussainn7.equilibrium.core.engine.BriefEngine
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.ui.charts.ChartReading
import com.hussainn7.equilibrium.ui.charts.ChartTitle
import com.hussainn7.equilibrium.ui.charts.Compared
import com.hussainn7.equilibrium.ui.charts.LoadDay
import com.hussainn7.equilibrium.ui.charts.LoadRangeChart
import com.hussainn7.equilibrium.ui.charts.Prose
import com.hussainn7.equilibrium.ui.charts.Say
import com.hussainn7.equilibrium.ui.charts.growsIn
import com.hussainn7.equilibrium.ui.charts.range
import com.hussainn7.equilibrium.ui.charts.rememberChartSelection
import com.hussainn7.equilibrium.ui.charts.rememberGrowth
import com.hussainn7.equilibrium.ui.charts.shortDuration
import com.hussainn7.equilibrium.ui.design.ChartKey
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.HeroVial
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.KeyMark
import com.hussainn7.equilibrium.ui.design.LineRow
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.SmallGauge
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.ThatFits
import com.hussainn7.equilibrium.ui.design.VialReading
import com.hussainn7.equilibrium.ui.design.gaugePosition
import com.hussainn7.equilibrium.ui.design.isLargeText
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.shell.AppState
import com.hussainn7.equilibrium.ui.shell.DayLabel
import com.hussainn7.equilibrium.ui.shell.DetailScreen
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.Sheet
import com.hussainn7.equilibrium.ui.shell.rememberNow
import com.hussainn7.equilibrium.ui.today.day.BalanceWords
import com.hussainn7.equilibrium.ui.today.day.LoadRuler
import com.hussainn7.equilibrium.ui.today.day.LoadShare
import com.hussainn7.equilibrium.ui.today.day.ZoneLines
import com.hussainn7.equilibrium.ui.today.day.ZoneTime
import com.hussainn7.equilibrium.ui.today.day.loadWord
import com.hussainn7.equilibrium.ui.today.day.rangeSummary
import com.hussainn7.equilibrium.ui.today.day.rangeWord
import java.time.ZoneId

/**
 * Load against the range that suits the day: where it stands, where it came from, and how it
 * fits the last weeks.
 */
@Composable
fun BalanceScreen(day: String) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val now by rememberNow()
    val isEvening = now.atZone(ZoneId.systemDefault()).hour >= BriefEngine.EVENING_HOUR
    val content = remember(app.summaries, app.settings, app.today, day, isEvening) { BalanceContent.of(day, app, isEvening) }
    DetailScreen("Balance", day) {
        if (content == null) {
            Text("No data for this day", Role.TITLE, Modifier.padding(horizontal = margin, vertical = 20.dp).semantics { heading() })
            return@DetailScreen
        }
        BalanceTop(content, isStale = content.isToday && app.isStale(now))
        if (content.shares.isNotEmpty()) SourcesPart(content)
        if (content.zones.any { it.minutes >= 0.5 }) ZonesPart(content.zones)
        DaysPart(content)
        content.words.trend?.let { TrendPart(it) }
        Part("How this is worked out") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { for (paragraph in content.words.method) Prose(paragraph) }
        }
        LineRow("Ask about your load", { navigator.sheet = Sheet.Ask(day, Sheet.Topic.LOAD) }) { Icon(IconKind.ASK, color = palette.ink2) }
    }
}

/** Worked out once per day and result. */
@Immutable
private class BalanceContent(
    val day: DaySummary,
    val isToday: Boolean,
    val today: String,
    val showsNumbers: Boolean,
    val words: BalanceWords,
    val shares: List<LoadShare>,
    val zones: List<ZoneTime>,
    /** Two weeks, oldest first. */
    val days: List<Pair<String, DaySummary?>>,
) {
    val reading = VialReading.of(day)
    val typical: Double? = day.balance.typicalLoad
    val chart: List<LoadDay> = days.map { (key, day) -> LoadDay(key, day?.let { VialReading.of(it).load }, day?.range) }

    companion object {
        fun of(key: String, app: AppState, isEvening: Boolean): BalanceContent? {
            val day = app.summary(key) ?: return null
            val isToday = key == app.today
            val showsNumbers = !app.settings.hideScores
            return BalanceContent(
                day, isToday, app.today, showsNumbers, BalanceWords(day, isToday, isEvening, showsNumbers),
                shares = LoadShare.all(day, app.settings.analysis.load.tau),
                zones = ZoneTime.all(day, app.history(key)),
                days = DayKey.last(14, key).map { it to app.summary(it) },
            )
        }
    }
}

@Composable
private fun BalanceTop(content: BalanceContent, isStale: Boolean) {
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = margin, end = margin, top = 18.dp), Arrangement.spacedBy(8.dp)) {
            Text(content.words.verdict, Role.TITLE, Modifier.semantics { heading() })
            Text(content.words.reason, Role.REASON)
        }
        Spacer(Modifier.height(32.dp))
        HeroVial(content.reading, content.day.date, isToday = content.isToday, isStale = isStale, showsNumbers = content.showsNumbers)
        Box(Modifier.padding(start = margin, end = margin, top = 16.dp, bottom = 22.dp)) { LoadValue(content) }
        EngravedRule()
    }
}

@Composable
private fun LoadValue(content: BalanceContent) {
    val load = content.reading.load
    if (load == null) {
        Text(
            if (content.isToday) "No load yet. It starts with the first heart rate of the day." else "No load was recorded.",
            Role.ROW, color = palette.ink2,
        )
        return
    }
    ThatFits(
        {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Amount(content, load, Modifier.alignBy(LastBaseline))
                Comparison(content, Modifier.alignBy(LastBaseline))
            }
        },
        {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Amount(content, load)
                Comparison(content)
            }
        },
        modifier = Modifier.semantics(mergeDescendants = true) {},
    )
}

@Composable
private fun Amount(content: BalanceContent, load: Double, modifier: Modifier = Modifier) = Text(
    if (content.showsNumbers) Say.whole(load) else content.reading.loadWord,
    if (content.showsNumbers) Role.DISPLAY else Role.TITLE, modifier, maxLines = 1,
)

@Composable
private fun Comparison(content: BalanceContent, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(if (content.isToday) "load so far" else "load that day", Role.LABEL, color = palette.ink2)
        if (content.showsNumbers) {
            if (content.typical != null) Compared("usual", Say.whole(content.typical)) else Text("out of 100", Role.LABEL, color = palette.ink2)
        }
    }
}

@Composable
private fun SourcesPart(content: BalanceContent) {
    Part("Where it came from", trailing = if (content.day.load.isEstimate) "Estimated" else "") {
        Column {
            if (content.showsNumbers) {
                val growth = rememberGrowth()
                LoadRuler(content.shares, content.typical, { growth.value }, Modifier.growsIn(growth))
                Text("One line is one point of load.", Role.AXIS, Modifier.padding(top = 8.dp, bottom = 12.dp), color = palette.ink2)
            }
            val total = content.shares.sumOf { it.points }.coerceAtLeast(1)
            content.shares.forEachIndexed { i, share ->
                if (i > 0) Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
                ShareRow(share, if (content.showsNumbers) "${share.points}" else portion(share.points.toDouble() / total))
            }
        }
    }
}

@Composable
private fun ShareRow(share: LoadShare, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 11.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).alignByBaseline()) {
            Text(share.name, Role.ROW)
            if (share.detail != null) Text(share.detail, Role.LABEL, color = palette.ink2)
        }
        Text(value, Role.ROW, Modifier.alignByBaseline(), weight = 600)
    }
}

private fun portion(part: Double): String = if (part > 0.6) "Most of it" else if (part > 0.35) "About half" else if (part > 0.1) "Some" else "A little"

@Composable
private fun ZonesPart(zones: List<ZoneTime>) {
    val longest = remember(zones) { zones.maxOf { maxOf(it.minutes, it.usual?.endInclusive ?: 0.0) } }
    // Lines need room: five minutes each on most days, more when the day was long.
    val step = listOf(1, 2, 5, 10, 15).firstOrNull { longest / it <= 66 } ?: 20
    val growth = rememberGrowth()
    Part("How hard your heart worked") {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.growsIn(growth), Arrangement.spacedBy(10.dp)) {
                for (zone in zones) {
                    ZoneRow(zone) { ZoneLines(zone, step, maxOf(longest, step * 10.0), { growth.value }) }
                }
            }
            val lines = KeyMark.LINES to if (step == 1) "One line is a minute" else "One line is $step minutes"
            if (zones.any { it.usual != null }) ChartKey(lines, KeyMark.BAND to "Your usual") else ChartKey(lines)
        }
    }
}

@Composable
private fun ZoneRow(zone: ZoneTime, lines: @Composable () -> Unit) {
    val isNone = zone.minutes < 0.5
    val name: @Composable (Modifier) -> Unit = { Text(zone.name, Role.LABEL, it, maxLines = 1) }
    val value: @Composable (Modifier) -> Unit = {
        Text(
            if (isNone) "none" else zone.minutes.shortDuration, Role.LABEL, it,
            color = if (isNone) palette.ink2 else palette.ink, weight = if (isNone) 500 else 600, align = TextAlign.End, maxLines = 1,
        )
    }
    val spoken = Modifier.clearAndSetSemantics { contentDescription = "${zone.name}: ${spoken(zone)}" }
    if (isLargeText) {
        Column(spoken, Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth()) {
                name(Modifier.weight(1f))
                value(Modifier)
            }
            lines()
        }
    } else {
        val density = LocalDensity.current
        Row(spoken, verticalAlignment = Alignment.Bottom) {
            name(Modifier.width(with(density) { 84.sp.toDp() }))
            Box(Modifier.weight(1f)) { lines() }
            value(Modifier.width(with(density) { 72.sp.toDp() }))
        }
    }
}

private fun spoken(zone: ZoneTime): String {
    val time = if (zone.minutes < 0.5) "none" else BriefEngine.duration(zone.minutes)
    val usual = zone.usual ?: return time
    return "$time, usually ${BriefEngine.duration(usual.start)} to ${BriefEngine.duration(usual.endInclusive)}"
}

@Composable
private fun DaysPart(content: BalanceContent) {
    val selection = rememberChartSelection()
    val summary = remember(content) { content.days.mapNotNull { it.second }.rangeSummary(content.today) }
    Part {
        ChartTitle("Two weeks", idle = summary, widest = if (content.showsNumbers) "100, range 88–100" else "In range") {
            selection.day?.let { reading(it, content) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            LoadRangeChart(content.chart, selection, typical = content.typical, showsNumbers = content.showsNumbers)
            ChartKey(
                *listOfNotNull(
                    KeyMark.BUBBLE to "Load",
                    if (content.chart.any { it.range != null }) KeyMark.RANGE to "Range that day" else null,
                    if (content.typical != null) KeyMark.TYPICAL_LINE to "Typical day" else null,
                ).toTypedArray(),
            )
        }
    }
}

private fun reading(key: String, content: BalanceContent): ChartReading {
    val name = DayLabel.short(key, content.today)
    val day = content.days.firstOrNull { it.first == key }?.second ?: return ChartReading(name, "no data")
    if (!content.showsNumbers) return ChartReading(name, day.rangeWord(isToday = key == content.today).lowercase())
    val load = Say.whole(day.load.score)
    val range = day.range ?: return ChartReading(name, "$load, no range")
    return ChartReading(name, "$load, range ${Say.whole(range.start)}–${Say.whole(range.endInclusive)}")
}

@Composable
private fun TrendPart(trend: BalanceWords.Trend) {
    Part(trend.title) {
        Text(trend.sentence, Role.LABEL, color = palette.ink2)
        Column(Modifier.clearAndSetSemantics {}, Arrangement.spacedBy(4.dp)) {
            SmallGauge(gaugePosition(trend.ratio, 0.8, 1.15), Modifier.fillMaxWidth(), usual = gaugePosition(1.0, 0.8, 1.15))
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text("Lighter", Role.AXIS, color = palette.ink2)
                Text("Harder", Role.AXIS, color = palette.ink2)
            }
        }
    }
}
