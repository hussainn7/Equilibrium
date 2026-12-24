package com.hussainn7.equilibrium.ui.settings.controls

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.isLargeText
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.shell.DetailFrame
import com.hussainn7.equilibrium.ui.shell.HeaderRule
import com.hussainn7.equilibrium.ui.shell.page

/**
 * The frame of a step: what it is about, and at the bottom what to do next, always in reach
 * of the thumb.
 *
 * @param stage what the step shows now. A new one fades in and starts at its top.
 * @param leadsOn false where nothing can be done, so there is no room for it either.
 */
@Composable
fun <T> StepScreen(
    title: String,
    stage: T,
    showsBack: Boolean = true,
    stageKey: (T) -> Any? = { it },
    leadsOn: (T) -> Boolean = { true },
    actions: @Composable ColumnScope.(T) -> Unit,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    var scroll by remember { mutableStateOf<ScrollState?>(null) }
    // Very large buttons would leave no room for the text above them.
    val isPinned = !isLargeText
    DetailFrame(title, rule = { scroll?.let { HeaderRule(it) } }, showsBack = showsBack) {
        Column(Modifier.fillMaxSize()) {
            AnimatedContent(
                stage, Modifier.weight(1f), contentKey = stageKey, contentAlignment = Alignment.TopStart, label = "stage",
                transitionSpec = { fadeIn(tween(250, 90)) togetherWith fadeOut(tween(120)) },
            ) { shown ->
                val own = rememberScrollState()
                if (stageKey(shown) == stageKey(stage)) SideEffect { scroll = own }
                Column(Modifier.fillMaxSize().verticalScroll(own)) {
                    Column(Modifier.page()) {
                        content(shown)
                        if (!isPinned && leadsOn(shown)) Actions { actions(shown) }
                    }
                }
            }
            if (isPinned && leadsOn(stage)) {
                // Lies on the end of the text, where a section may have a rule of its own.
                EngravedRule(Modifier.offset(y = (-2).dp))
                Box(Modifier.page()) { Actions { actions(stage) } }
            }
        }
    }
}

@Composable
private fun Actions(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = margin, end = margin, top = 14.dp, bottom = 14.dp),
        Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally, content,
    )
}
