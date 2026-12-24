package com.hussainn7.equilibrium.ui.design

import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.days
import kotlin.test.Test
import kotlin.test.assertEquals

class VialReadingTest {
    private fun day(load: Double, state: BalanceState): DaySummary {
        val day = days(30).getValue(TODAY)
        return day.copy(
            load = day.load.copy(score = load),
            balance = day.balance.copy(state = state, load = load, targetLow = 55.9, targetHigh = 73.9),
        )
    }

    @Test
    fun `a load right at the edge is where its word says`() {
        val inside = VialReading.of(day(74.3, BalanceState.BALANCED))
        assertEquals("Load is inside today’s range.", inside.spoken(showsNumbers = false))
        assertEquals(inside.high, inside.load)
        assertEquals("Load is above today’s range.", VialReading.of(day(74.6, BalanceState.OVER)).spoken(showsNumbers = false))
        assertEquals("Load is below that day’s range.", VialReading.of(day(55.4, BalanceState.ROOM)).spoken(isToday = false, showsNumbers = false))
    }
}
