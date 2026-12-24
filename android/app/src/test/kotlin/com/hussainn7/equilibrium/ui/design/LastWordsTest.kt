package com.hussainn7.equilibrium.ui.design

import org.junit.Assert.assertEquals
import org.junit.Test

class LastWordsTest {
    @Test
    fun `keeps short last words with the ones before`() {
        assertEquals("Your average over 30 days\u00A0was\u00A068.", "Your average over 30 days was 68.".keepingLastWords)
        assertEquals("It is an estimate, so watch the\u00A0direction.", "It is an estimate, so watch the direction.".keepingLastWords)
        assertEquals("Your heart rate stayed\u00A0at\u00A063\u00A0ms.", "Your heart rate stayed at 63\u00A0ms.".keepingLastWords)
    }

    @Test
    fun `leaves long words, short lines and empty text alone`() {
        val texts = listOf("", "Rest", "As usual today", "It is an estimate, so watch the development.", "More than usual last night, understandably so")
        for (text in texts) assertEquals(text, text.keepingLastWords)
    }
}
