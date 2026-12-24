package com.hussainn7.equilibrium.ui.welcome

import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import com.hussainn7.equilibrium.ui.design.HeroVial
import com.hussainn7.equilibrium.ui.design.PrimaryButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.VialReading
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.reducesMotion
import com.hussainn7.equilibrium.ui.settings.controls.Choices
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
import com.hussainn7.equilibrium.ui.settings.controls.StepScreen
import kotlinx.coroutines.delay

/** Three moments, in the words Today uses for them. */
private enum class Moment(val label: String, val verdict: String, val reason: String, load: Double, low: Double, high: Double) {
    GOOD_NIGHT("Good night", "Room to push", "You slept well, so the range sits high.", 6.0, 40.0, 58.0),
    AFTER_RUN("After a run", "In balance", "Your run moved the bubble into the range.", 49.0, 40.0, 58.0),
    SHORT_NIGHT("Short night", "Ease off today", "You slept too little, so the range moves down.", 6.0, 16.0, 34.0),
    ;

    val reading = VialReading(load, low, high, typical = 36.0, VialReading.State.KNOWN)
}

/** The whole idea in one drawing: the night sets the range, the day moves the bubble. */
@Composable
internal fun IntroScreen(onNext: () -> Unit, finish: () -> Unit) {
    val context = LocalContext.current
    var moment by rememberSaveable { mutableStateOf(Moment.GOOD_NIGHT) }
    // Someone who has touched the drawing plays it alone from then on.
    var isPlaying by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        val isRead = context.getSystemService<AccessibilityManager>()?.isTouchExplorationEnabled == true
        if (isRead || context.reducesMotion()) return@LaunchedEffect
        // Shows once, unasked, that the bubble answers to the day.
        delay(2800)
        if (isPlaying) moment = Moment.AFTER_RUN
        isPlaying = false
    }
    StepScreen(
        "Equilibrium", stage = Unit, showsBack = false,
        actions = {
            PrimaryButton("Use my own data", onNext)
            DemoButton(finish)
        },
    ) {
        Opening(
            "How much suits you today?",
            "Your night sets the yellow range. Your day moves the bubble. Between the marks, you are in balance.",
        )
        HeroVial(moment.reading, "welcome", Modifier.padding(top = 8.dp))
        Crossfade(moment, animationSpec = tween(250), label = "moment") { shown ->
            Column(
                Modifier.fillMaxWidth().padding(start = margin, end = margin, top = 16.dp).defaultMinSize(minHeight = 50.dp)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                Arrangement.spacedBy(4.dp),
            ) {
                Text(shown.verdict, Role.SECTION)
                SmallPrint(shown.reason)
            }
        }
        Choices(
            Moment.entries.map { it to it.label }, moment,
            {
                isPlaying = false
                moment = it
            },
            Modifier.padding(start = margin, end = margin, top = 16.dp, bottom = 24.dp),
        )
    }
}
