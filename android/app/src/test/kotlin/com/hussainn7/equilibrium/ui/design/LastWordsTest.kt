package com.hussainn7.equilibrium.ui.design

import org.junit.Assert.assertEquals
import org.junit.Test

class LastWordsTest {
    @Test
    fun `keeps a short last word with the one before`() {
        assertEquals("Your average over 30 days was 68.", "Your average over 30 days was 68.".keepingLastWords)
    }

    @Test
    fun `leaves long words, short lines and empty text alone`() {
        for (text in listOf("", "Rest", "As usual today", "It is an estimate, so watch the development.")) {
            assertEquals(text, text.keepingLastWords)
        }
    }
}
