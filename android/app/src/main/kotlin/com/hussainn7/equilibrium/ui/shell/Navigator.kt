package com.hussainn7.equilibrium.ui.shell

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.toMutableStateList
import androidx.navigation3.runtime.NavKey
import com.hussainn7.equilibrium.core.engine.Vital
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.settings.SettingsPage
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class Tab(val title: String, val icon: IconKind) {
    TODAY("Today", IconKind.TODAY),
    TRENDS("Trends", IconKind.TRENDS),
    BODY("Body", IconKind.BODY),
}

/** What fills the screen: a tab, or something that opened on top of it. Each detail belongs to one day. */
@Serializable
sealed interface Route : NavKey {
    @Serializable
    data class Root(val tab: Tab) : Route

    @Serializable
    data class Sleep(val day: String) : Route

    @Serializable
    data class Recovery(val day: String) : Route

    @Serializable
    data class Balance(val day: String) : Route

    @Serializable
    data class Vitals(val day: String) : Route

    @Serializable
    data class VitalDetail(val vital: Vital, val day: String) : Route

    @Serializable
    data object Settings : Route

    /** One page of Settings, which can also open without passing its list. */
    @Serializable
    data class Setting(val page: SettingsPage) : Route
}

/** What comes up from below. */
@Serializable
sealed interface Sheet {
    /** Questions about a day; [topic] picks the ones offered first. */
    @Serializable
    data class Ask(val day: String, val topic: Topic) : Sheet

    @Serializable
    data class Notes(val day: String) : Sheet

    enum class Topic { TODAY, SLEEP, RECOVERY, LOAD, TRENDS }
}

/** Where the person is. Widgets and notifications lead here through `equilibrium://` links. */
@Stable
class Navigator private constructor(saved: Saved) {
    constructor() : this(Saved(Tab.TODAY, Tab.entries.associateWith { listOf(Route.Root(it)) }))

    var tab by mutableStateOf(saved.tab)
        private set
    private val stacks = saved.stacks.mapValues { it.value.toMutableStateList() }
    val stack: List<Route> get() = stacks.getValue(tab)
    var sheet by mutableStateOf(saved.sheet)

    /** Goes up when the tab that is already open is tapped again: scroll to the top. */
    var reselected by mutableIntStateOf(0)
        private set

    fun select(next: Tab) {
        val stack = stacks.getValue(tab)
        when {
            next != tab -> tab = next
            stack.size > 1 -> stack.removeRange(1, stack.size)
            else -> reselected++
        }
    }

    fun open(route: Route) {
        stacks.getValue(tab).add(route)
    }

    /** False when there is nowhere to go back to. */
    fun back(): Boolean {
        val stack = stacks.getValue(tab)
        return when {
            stack.size > 1 -> {
                stack.removeAt(stack.lastIndex)
                true
            }
            tab != Tab.TODAY -> {
                tab = Tab.TODAY
                true
            }
            else -> false
        }
    }

    /** Back to the start of the app, with nothing open in any tab. */
    fun reset() {
        sheet = null
        Tab.entries.reversed().forEach(::root)
    }

    /** `today`, `sleep`, `recovery`, `balance`, `vitals`, `trends`, `body`, `notes`, `ask` or `settings`. */
    fun open(link: String?, today: String) {
        sheet = null
        when (link) {
            "sleep" -> detail(Route.Sleep(today))
            "recovery" -> detail(Route.Recovery(today))
            "balance" -> detail(Route.Balance(today))
            "vitals" -> detail(Route.Vitals(today))
            "settings" -> detail(Route.Settings)
            "trends" -> root(Tab.TRENDS)
            "body" -> root(Tab.BODY)
            "notes" -> sheet = Sheet.Notes(today)
            "ask" -> sheet = Sheet.Ask(today, Sheet.Topic.TODAY)
            else -> root(Tab.TODAY)
        }
    }

    @Serializable
    private data class Saved(val tab: Tab, val stacks: Map<Tab, List<Route>>, val sheet: Sheet? = null)

    companion object {
        /** Keeps the place when Android rebuilds the screen. */
        val Saver = Saver<Navigator, String>(
            save = { nav -> Json.encodeToString(Saved(nav.tab, nav.stacks.mapValues { it.value.toList() }, nav.sheet)) },
            restore = { Navigator(Json.decodeFromString<Saved>(it)) },
        )
    }

    private fun root(next: Tab) {
        tab = next
        stacks.getValue(next).run { if (size > 1) removeRange(1, size) }
    }

    private fun detail(route: Route) {
        root(Tab.TODAY)
        open(route)
    }
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator") }
