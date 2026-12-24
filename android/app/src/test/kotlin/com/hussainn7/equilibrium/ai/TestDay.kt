package com.hussainn7.equilibrium.ai

import com.hussainn7.equilibrium.core.ai.DailyContextBuilder
import com.hussainn7.equilibrium.core.data.DemoData
import com.hussainn7.equilibrium.core.engine.Analyzer
import java.time.Instant
import java.time.ZoneOffset

/** The last day of the demo, with everything known about it. */
object TestDay {
    private val days = DemoData.generate(now = Instant.parse("2026-06-17T15:00:00Z"), zone = ZoneOffset.UTC).days
    val history = Analyzer.run(days).toSortedMap().values.toList()
    val summary = history.last()
    val score = summary.recovery!!.score
    val context = DailyContextBuilder.build(summary, history.dropLast(1))
}
