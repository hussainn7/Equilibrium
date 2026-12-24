package com.hussainn7.equilibrium.ui.today.day

import com.hussainn7.equilibrium.ui.today.day.TodayPart.ASK
import com.hussainn7.equilibrium.ui.today.day.TodayPart.HEART
import com.hussainn7.equilibrium.ui.today.day.TodayPart.NIGHT
import com.hussainn7.equilibrium.ui.today.day.TodayPart.QUESTION
import com.hussainn7.equilibrium.ui.today.day.TodayPart.VITALS
import com.hussainn7.equilibrium.ui.today.day.TodayPart.WEEK
import kotlin.test.Test
import kotlin.test.assertEquals

class TodayLayoutTest {
    @Test
    fun `everything is shown until someone changes it`() {
        assertEquals(TodayPart.entries, TodayLayout.of("").shown)
    }

    @Test
    fun `order and hidden parts survive being stored`() {
        val layout = TodayLayout().moved(WEEK, 0).toggled(HEART)
        assertEquals("week vitals -heart night question ask", layout.stored)
        assertEquals(layout, TodayLayout.of(layout.stored))
        assertEquals(listOf(WEEK, VITALS, NIGHT, QUESTION, ASK), layout.shown)
        assertEquals(TodayPart.entries.toSet(), layout.toggled(HEART).shown.toSet())
    }

    @Test
    fun `a part never leaves the list`() {
        assertEquals(VITALS, TodayLayout().moved(VITALS, 99).shown.last())
        assertEquals(ASK, TodayLayout().moved(ASK, -3).shown.first())
    }

    @Test
    fun `new parts join at the end, unknown and repeated ones are left out`() {
        assertEquals(listOf(NIGHT, VITALS, WEEK, QUESTION, ASK), TodayLayout.of("night moon -heart night vitals").shown)
    }
}
