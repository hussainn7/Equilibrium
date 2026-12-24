package com.hussainn7.equilibrium.ui.notes

import com.hussainn7.equilibrium.core.engine.FactorEffect
import com.hussainn7.equilibrium.core.model.JournalEntry
import com.hussainn7.equilibrium.core.model.JournalFactor
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.daysAgo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NotesTest {
    private val tomorrow = daysAgo(-1)
    private val none = JournalEntry(TODAY)
    private val sauna = JournalEntry(TODAY, setOf(JournalFactor.SAUNA))

    @Test
    fun `an emptied line keeps every other answer`() {
        assertEquals(sauna.copy(note = "late flight"), sauna.withLine(TODAY, "late flight", keepsNone = false))
        assertEquals(sauna, sauna.copy(note = "late flight").withLine(TODAY, "", keepsNone = false))
        assertEquals(none, none.copy(note = "late flight").withLine(TODAY, "", keepsNone = true))
        // The line was the only answer, so the day is unanswered again.
        assertNull(none.copy(note = "late flight").withLine(TODAY, "", keepsNone = false))
        assertEquals(none.copy(note = "late flight"), null.withLine(TODAY, "late flight", keepsNone = false))
    }

    @Test
    fun `none of these replaces the factors and is taken back by a second tap`() {
        assertEquals(none, null.withNoneToggled(TODAY))
        assertEquals(none, sauna.withNoneToggled(TODAY))
        assertNull(none.withNoneToggled(TODAY))
        assertEquals(none.copy(note = "late flight"), sauna.copy(note = "late flight").withNoneToggled(TODAY))
    }

    @Test
    fun `days run from the first one to the coming night`() {
        assertEquals(daysAgo(40)..tomorrow, notedDays(setOf(daysAgo(3), daysAgo(40)), setOf(daysAgo(5)), TODAY))
        assertEquals(daysAgo(50)..tomorrow, notedDays(setOf(daysAgo(3)), setOf(daysAgo(50)), TODAY))
        assertEquals(daysAgo(30)..tomorrow, notedDays(emptySet(), emptySet(), TODAY))
        assertTrue(TODAY in notedDays(setOf(tomorrow), emptySet(), TODAY))
    }

    @Test
    fun `the question names the day before the night`() {
        assertEquals("Anything different today?", question(tomorrow, TODAY))
        assertEquals("Anything different yesterday?", question(TODAY, TODAY))
        assertEquals("Anything different that day?", question(daysAgo(1), TODAY))
    }

    @Test
    fun `what is still counted says how many nights are missing`() {
        fun entries(with: Int, without: Int) =
            (List(with) { setOf(JournalFactor.ALCOHOL) } + List(without) { emptySet() }).mapIndexed { i, factors -> JournalEntry(daysAgo(i), factors) }
        fun words(with: Int, without: Int) = Findings.waiting(entries(with, without), emptySet()).single().words
        assertEquals("Two more nights with it and three without it until this can be compared", words(1, 0))
        assertEquals("One more night until this can be compared", words(2, 5))
        assertEquals("One more night without it until this can be compared", words(4, 2))
        assertTrue(Findings.waiting(entries(0, 5), emptySet()).isEmpty())
        assertTrue(Findings.waiting(entries(3, 3), setOf(JournalFactor.ALCOHOL)).isEmpty())
    }

    @Test
    fun `small differences are noise and hidden scores stay hidden`() {
        fun words(difference: Double, showsScores: Boolean = true) =
            differenceWords(FactorEffect(JournalFactor.STRESS, 60 + difference, 60.0, 8, 12), showsScores)
        assertEquals("12 points lower, 8 nights", words(-12.0))
        assertEquals("higher, 8 nights", words(5.0, showsScores = false))
        assertEquals("no clear difference, 8 nights", words(-2.4))
    }
}
