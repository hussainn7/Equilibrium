package com.hussainn7.equilibrium.ui.welcome

import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.data.AppProblem
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.settings.data.FoundData
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class ConnectingTest {
    private val earlier = 1_000L
    private val now = 2_000L
    private val nothing = FoundData.count(emptyMap(), TODAY)
    private val steps = FoundData.count(mapOf(TODAY to DayRecord(TODAY, steps = 10)), TODAY)
    private val problem = AppProblem("Health Connect didn’t answer.")

    @Test
    fun `what a sync brought decides where it leads`() {
        assertEquals(Stage.Steps, stage(hasTried = false, isBusy = false, null, null, steps, null))
        assertEquals(Stage.Reading, stage(hasTried = true, isBusy = true, null, null, nothing, null))
        assertEquals(Stage.Found(steps), stage(hasTried = true, isBusy = false, null, now, steps, null))
        // The repository says the same thing as a problem for Today. Here it has a page of its own.
        assertEquals(Stage.Nothing, stage(hasTried = true, isBusy = false, null, now, nothing, problem))
    }

    @Test
    fun `days from an earlier connection don't hide that this one failed`() {
        assertEquals(Stage.Failed(problem), stage(hasTried = true, isBusy = false, earlier, earlier, steps, problem))
        assertEquals(Stage.Found(steps), stage(hasTried = true, isBusy = false, earlier, now, steps, null))
        assertEquals(Stage.Failed(problem), stage(hasTried = true, isBusy = false, null, null, nothing, problem))
    }

    @Test
    fun `an old count never shows as the result`() {
        assertEquals(Stage.Reading, stage(hasTried = true, isBusy = false, null, now, found = null, null))
    }

    @Test
    fun `the words follow the number of nights`() {
        assertEquals("One night found", foundTitle(1))
        assertEquals("84 nights found", foundTitle(84))
        assertContains(foundWords(0), "after the first night")
        assertContains(foundWords(2), "After three nights")
        assertContains(foundWords(4), "can already compare")
        assertContains(foundWords(5), "Enough to know your usual")
    }

    @Test
    fun `sleep that isn't shared is no lack of nights`() {
        assertEquals("No nights yet", foundTitle(0))
        assertEquals("Your sleep is missing", foundTitle(0, sharesSleep = false))
        assertContains(foundWords(0, sharesSleep = false), "Sleep is the one thing")
        assertEquals("12 nights found", foundTitle(12, sharesSleep = false))
    }
}
