package com.hussainn7.equilibrium.ui.shell

import androidx.compose.runtime.saveable.SaverScope
import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.ui.TODAY
import com.hussainn7.equilibrium.ui.settings.SettingsPage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class NavigatorTest {
    private fun rebuilt(navigator: Navigator): Navigator {
        val saved = with(Navigator.Saver) { SaverScope { true }.save(navigator) }
        return assertNotNull(Navigator.Saver.restore(assertNotNull(saved)))
    }

    @Test
    fun `every page of Settings and an open sheet are still there after Android rebuilds the screen`() {
        val pages = listOf(
            SettingsPage.Source, SettingsPage.Connect, SettingsPage.Erase, SettingsPage.Scores, SettingsPage.Privacy, SettingsPage.Licences,
            SettingsPage.Choices, SettingsPage.Choice(AiChoice.LOCAL), SettingsPage.Models, SettingsPage.Sent, SettingsPage.Handoff(TODAY, "Why “low”?"),
        )
        val navigator = Navigator()
        navigator.open(Route.Settings)
        for (page in pages) navigator.open(Route.Setting(page))
        navigator.sheet = Sheet.Ask(TODAY, Sheet.Topic.SLEEP)
        val restored = rebuilt(navigator)
        assertEquals(navigator.stack.toList(), restored.stack.toList())
        assertEquals(navigator.sheet, restored.sheet)
    }

    @Test
    fun `starting over closes everything in every tab`() {
        val navigator = Navigator()
        navigator.open(Route.Settings)
        navigator.select(Tab.BODY)
        navigator.open(Route.Settings)
        navigator.sheet = Sheet.Notes(TODAY)
        navigator.reset()
        assertEquals(Tab.TODAY, navigator.tab)
        assertNull(navigator.sheet)
        assertFalse(navigator.back())
        navigator.select(Tab.BODY)
        assertEquals(listOf<Route>(Route.Root(Tab.BODY)), navigator.stack.toList())
    }
}
