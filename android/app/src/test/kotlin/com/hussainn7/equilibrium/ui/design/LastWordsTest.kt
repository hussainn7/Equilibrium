package com.hussainn7.equilibrium.ui.design

import org.junit.Assert.assertEquals
import org.junit.Test

class LastWordsTest {
    @Test
    fun `keeps short last words with the ones before`() {
        assertEquals("Your average over 30 days was 68.", "Your average over 30 days was 68.".keepingLastWords)
    }

    @Test
    fun `leaves long words, short lines and empty text alone`() {
        for (text in listOf("", "Rest", "As usual today", "It is an estimate, so watch the development.", "Sleep moved it more than usual, understandably so")) {
            assertEquals(text, text.keepingLastWords)
        }
    }
}
