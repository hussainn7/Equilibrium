package com.hussainn7.equilibrium.ui.settings

import androidx.compose.foundation.text.input.TextFieldState
import com.hussainn7.equilibrium.ui.settings.about.flowing
import com.hussainn7.equilibrium.ui.settings.controls.DialScale
import com.hussainn7.equilibrium.ui.settings.controls.oneParagraph
import kotlin.test.Test
import kotlin.test.assertEquals

class ControlsTest {
    @Test
    fun `a dial stays on its lines`() {
        val scale = DialScale(300..660, step = 6, major = 60)
        assertEquals(60, scale.last)
        assertEquals(480, scale.value(scale.index(480)))
        // Set elsewhere, between two lines.
        assertEquals(480, scale.value(scale.index(482)))
        assertEquals(300, scale.value(scale.index(100)))
        assertEquals(660, scale.value(99))
    }

    @Test
    fun `pasted text becomes one paragraph and is cut to length`() {
        fun typed(text: String, longest: Int): String {
            val state = TextFieldState()
            state.edit {
                append(text)
                with(oneParagraph(longest)) { transformInput() }
            }
            return state.text.toString()
        }
        assertEquals("one two", typed("one \n\n two", 20))
        assertEquals("one t", typed("one\ntwo", 5))
        assertEquals("one two ", typed("one two ", 20))
    }

    @Test
    fun `licences lose the breaks inside their paragraphs`() {
        val text = "Copyright 2020\r\nThe Authors\r\n\r\n-----------\r\nSIL OPEN FONT LICENSE\r\n-----------\r\n\r\nPREAMBLE\r\nThe goals of\r\nthis licence"
        assertEquals("Copyright 2020 The Authors\n\nSIL OPEN FONT LICENSE\n\nPREAMBLE\nThe goals of this licence", flowing(text))
    }
}
