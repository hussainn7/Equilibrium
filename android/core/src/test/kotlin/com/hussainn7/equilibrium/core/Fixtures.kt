package com.hussainn7.equilibrium.core

import com.hussainn7.equilibrium.core.data.EquilibriumJson
import com.hussainn7.equilibrium.core.model.DayRecord
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object Fixtures {
    /** The zone the fixtures were made in. */
    val zone: ZoneId = ZoneId.of("America/New_York")

    val daysText: String get() = file("days.json")
    val expectedText: String get() = file("expected.json")
    val assistantText: String get() = file("assistant.json")
    val answerChecksText: String get() = file("answer-checks.json")
    val days: Map<String, DayRecord> get() = EquilibriumJson.decodeFromString(daysText)

    private fun file(name: String) = File(checkNotNull(System.getProperty("fixtures")), name).readText()
}

fun at(day: String, hour: Double, zone: ZoneId = ZoneId.systemDefault()): Instant =
    LocalDate.parse(day).atStartOfDay(zone).toInstant().plusSeconds((hour * 3600).toLong())
