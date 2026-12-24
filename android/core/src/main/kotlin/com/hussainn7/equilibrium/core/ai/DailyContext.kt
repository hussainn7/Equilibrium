package com.hussainn7.equilibrium.core.ai

/** One computed statement. The app owns every number; a model only picks and phrases. */
data class Fact(val id: String, val text: String)

data class DailyContext(
    val date: String,
    val facts: List<Fact>,
    /** One short row per day, oldest first. */
    val days: List<String>,
    /** Words stand where the scores would be, so a model can't repeat a score. */
    val hidesScores: Boolean = false,
) {
    /** Plain lines, because the keys and quotes of JSON cost tokens. */
    fun rendered(includeDays: Boolean = false): String = buildList {
        add("DATE $date")
        add("FACTS")
        facts.mapTo(this) { "${it.id}: ${it.text}" }
        if (includeDays && days.isNotEmpty()) {
            add("DAYS (date recovery hrv_ms resting_hr slept load)")
            addAll(days)
        }
    }.joinToString("\n")
}
