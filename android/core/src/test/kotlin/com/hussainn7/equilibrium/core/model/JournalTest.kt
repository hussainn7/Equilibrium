package com.hussainn7.equilibrium.core.model

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class JournalTest {
    @Test
    fun takingTheLastFactorBackLeavesTheDayUnanswered() {
        val entry = JournalEntry("2026-06-16", setOf(JournalFactor.ALCOHOL))
        assertEquals(entry, JournalEntry("2026-06-16").toggled(JournalFactor.ALCOHOL))
        assertNull(entry.toggled(JournalFactor.ALCOHOL))
    }

    @Test
    fun aNoteKeepsTheEntry() {
        val entry = JournalEntry("2026-06-16", setOf(JournalFactor.ALCOHOL), note = "Wedding")
        assertEquals(entry.copy(factors = emptySet()), entry.toggled(JournalFactor.ALCOHOL))
    }
}
