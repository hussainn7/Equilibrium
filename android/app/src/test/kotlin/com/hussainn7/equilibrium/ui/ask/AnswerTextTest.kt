package com.hussainn7.equilibrium.ui.ask

import kotlin.test.Test
import kotlin.test.assertEquals

class AnswerTextTest {
    @Test
    fun `a number and its unit stay together`() {
        assertEquals("You slept 7_h_43_min.", shown("You slept 7 h 43 min."))
        assertEquals("About 8_h of 7_h_36_min", shown("About 8 h of 7 h 36 min"))
        assertEquals("53_bpm, 62_ms and 14.3_rpm", shown("53 bpm, 62 ms and 14.3 rpm"))
        assertEquals("On 3 mornings 2 minutes", shown("On 3 mornings 2 minutes"))
    }

    private fun shown(text: String) = text.keepingUnits.replace(' ', '_')
}
