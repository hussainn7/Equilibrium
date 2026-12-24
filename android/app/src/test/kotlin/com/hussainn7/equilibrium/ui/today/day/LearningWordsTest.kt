package com.hussainn7.equilibrium.ui.today.day

import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.days
import com.hussainn7.equilibrium.ui.daysAgo
import kotlin.test.Test
import kotlin.test.assertEquals

class LearningWordsTest {
    private val settled = days(30).getValue(TODAY)

    private fun day(state: BalanceState): DaySummary = settled.copy(balance = settled.balance.copy(state = state, load = 45.0, typicalLoad = 40.0))

    @Test
    fun `a load in words is compared with the range only`() {
        val short = day(BalanceState.ROOM)
        assertEquals("above usual", short.loadWord(isToday = false, hidesScores = false))
        assertEquals("under range", short.loadWord(isToday = false, hidesScores = true))
        assertEquals("no range", day(BalanceState.UNKNOWN).loadWord(isToday = false, hidesScores = true))
        assertEquals("in your range", day(BalanceState.BALANCED).loadWord(isToday = false, hidesScores = true))
        assertEquals("so far", short.loadWord(isToday = true, hidesScores = true))
    }

    @Test
    fun `the first nights judge no day`() {
        val early = days(2)
        assertEquals("So far", early.getValue(TODAY).rangeWord(isToday = true))
        assertEquals("Learning", early.getValue(daysAgo(1)).rangeWord(isToday = false))
        assertEquals("Learning your usual", early.values.toList().rangeSummary(TODAY))
        assertEquals("", emptyList<DaySummary>().rangeSummary(TODAY))
    }
}
