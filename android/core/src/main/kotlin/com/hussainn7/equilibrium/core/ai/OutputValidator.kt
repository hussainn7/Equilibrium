package com.hussainn7.equilibrium.core.ai

sealed interface OutputCheck {
    data object Ok : OutputCheck
    data object Empty : OutputCheck
    data class UnknownNumbers(val numbers: List<String>) : OutputCheck
    data class MedicalWording(val words: List<String>) : OutputCheck
}

/**
 * Last gate before model text reaches the screen. Fails closed: the caller shows
 * the rule-based text instead.
 */
object OutputValidator {
    /** Word beginnings that turn an observation into a diagnosis or a treatment. */
    private val blocked = listOf(
        "diagnos", "disease", "disorder", "syndrome", "apnea", "apnoea", "arrhythmi", "fibrillation", "afib",
        "infection", "covid", "influenza", "anemi", "hypertension", "depress", "burnout", "medication", "dosage",
        "prescri", "supplement", "you are sick", "you are ill", "you have a cold", "you have a fever",
        "you have a virus", "you have the flu", "heart attack", "stroke",
    ).associateWith { Regex("\\b" + Regex.escape(it), RegexOption.IGNORE_CASE) }

    /** Numbers every answer may use: seven day rows, thirty nights of history, scores out of 100. */
    private val alwaysKnown = setOf("7", "30", "100")

    private val number = Regex("\\p{Nd}+(?:[.,]\\p{Nd}+)?")

    fun check(text: String, sources: List<String>): OutputCheck {
        if (text.isBlank()) return OutputCheck.Empty

        val words = blocked.filterValues { it.containsMatchIn(text) }.keys
        if (words.isNotEmpty()) return OutputCheck.MedicalWording(words.toList())

        val unknown = numbers(text) - alwaysKnown - sources.flatMapTo(HashSet(), ::numbers)
        return if (unknown.isEmpty()) OutputCheck.Ok else OutputCheck.UnknownNumbers(unknown.sorted())
    }

    /** "58", "58.0" and "58,0" count as the same number. */
    private fun numbers(text: String): Set<String> = number.findAll(text).mapTo(HashSet()) {
        it.value.replace(',', '.').toBigDecimalOrNull()?.stripTrailingZeros()?.toPlainString() ?: it.value
    }
}
