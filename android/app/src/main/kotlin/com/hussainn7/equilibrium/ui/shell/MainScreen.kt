package com.hussainn7.equilibrium.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.hussainn7.equilibrium.ui.ask.AskSheet
import com.hussainn7.equilibrium.ui.body.BodyScreen
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.enamel
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.notes.NotesSheet
import com.hussainn7.equilibrium.ui.settings.SettingsScreen
import com.hussainn7.equilibrium.ui.today.BalanceScreen
import com.hussainn7.equilibrium.ui.today.RecoveryScreen
import com.hussainn7.equilibrium.ui.today.SleepScreen
import com.hussainn7.equilibrium.ui.today.TodayScreen
import com.hussainn7.equilibrium.ui.today.VitalScreen
import com.hussainn7.equilibrium.ui.today.VitalsScreen
import com.hussainn7.equilibrium.ui.trends.TrendsScreen
import com.hussainn7.equilibrium.ui.design.Role as Type

/** The three tabs, what opens on top of them, and the sheets. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val navigator = LocalNavigator.current
    val tabs = rememberSaveableStateHolder()
    BackHandler(navigator.stack.size == 1 && navigator.tab != Tab.TODAY) { navigator.back() }

    Column(Modifier.fillMaxSize().enamel()) {
        Box(Modifier.weight(1f)) {
            // Each tab keeps its place while another one is open.
            key(navigator.tab) { tabs.SaveableStateProvider(navigator.tab) { Screens(navigator) } }
        }
        TabBar(navigator)
    }

    navigator.sheet?.let { sheet ->
        ModalBottomSheet(
            onDismissRequest = { navigator.sheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.enamel,
            shape = RectangleShape,
            dragHandle = null,
        ) {
            when (sheet) {
                is Sheet.Ask -> AskSheet(sheet.day, sheet.topic)
                is Sheet.Notes -> NotesSheet(sheet.day)
            }
        }
    }
}

@Composable
private fun Screens(navigator: Navigator) {
    NavDisplay(
        backStack = navigator.stack,
        onBack = { navigator.back() },
        transitionSpec = {
            slideInHorizontally(tween(260)) { it } togetherWith slideOutHorizontally(tween(260)) { -it / 4 } + fadeOut(tween(260))
        },
        popTransitionSpec = {
            slideInHorizontally(tween(260)) { -it / 4 } + fadeIn(tween(260)) togetherWith slideOutHorizontally(tween(260)) { it }
        },
        predictivePopTransitionSpec = {
            slideInHorizontally(tween(260)) { -it / 4 } + fadeIn(tween(260)) togetherWith slideOutHorizontally(tween(260)) { it }
        },
        entryProvider = entryProvider {
            entry<Route.Root> {
                when (it.tab) {
                    Tab.TODAY -> TodayScreen()
                    Tab.TRENDS -> TrendsScreen()
                    Tab.BODY -> BodyScreen()
                }
            }
            entry<Route.Sleep> { SleepScreen(it.day) }
            entry<Route.Recovery> { RecoveryScreen(it.day) }
            entry<Route.Balance> { BalanceScreen(it.day) }
            entry<Route.Vitals> { VitalsScreen(it.day) }
            entry<Route.VitalDetail> { VitalScreen(it.vital, it.day) }
            entry<Route.Settings> { SettingsScreen() }
            entry<Route.AssistantSettings> { SettingsScreen(startsAtAssistant = true) }
        },
    )
}

/** Engraved like the rest: a rule, three signs, and a tick that slides to the open tab. */
@Composable
private fun TabBar(navigator: Navigator) {
    val colors = palette
    val position by animateFloatAsState(navigator.tab.ordinal.toFloat(), tween(260), label = "tab")
    Column(Modifier.fillMaxWidth().background(colors.enamel)) {
        EngravedRule()
        Row(
            Modifier.fillMaxWidth().sideInsets().drawBehind {
                val width = size.width / Tab.entries.size
                drawRect(colors.ink, Offset((position + 0.5f) * width - 1.2.dp.toPx(), -2.dp.toPx()), Size(2.4.dp.toPx(), 9.dp.toPx()))
            }.navigationBarsPadding(),
        ) {
            for (tab in Tab.entries) {
                val isOn = tab == navigator.tab
                val color = if (isOn) colors.ink else colors.ink2
                Column(
                    Modifier.weight(1f).selectable(
                        isOn, interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Tab,
                    ) { navigator.select(tab) }.padding(top = 10.dp, bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(tab.icon, color = color)
                    Text(tab.title, Type.AXIS, color = color, weight = if (isOn) 650 else 500, maxLines = 1)
                }
            }
        }
    }
}
