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
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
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
import com.hussainn7.equilibrium.ui.design.tick
import com.hussainn7.equilibrium.ui.settings.controls.Choices
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
import com.hussainn7.equilibrium.ui.settings.controls.StepScreen
import kotlinx.coroutines.delay

/** Where the bubble is, in words close to the ones Today uses. */
internal enum class Place(val verdict: String, val reason: String) {
    BELOW("Room to push", "You slept well, so you can do more today."),
    BELOW_TIRED("Ease off today", "You slept badly, so aim lower today."),
    INSIDE("In balance", "This is the right amount for today."),
    ABOVE("That’s plenty", "More than your body is ready for today."),
}

internal fun introReading(load: Double, sleptWell: Boolean) =
    VialReading(load, if (sleptWell) 40.0 else 16.0, if (sleptWell) 58.0 else 34.0, typical = 36.0, VialReading.State.KNOWN)

internal fun introPlace(load: Double, sleptWell: Boolean): Place {
    val reading = introReading(load, sleptWell)
    return when {
        load > reading.high -> Place.ABOVE
        load >= reading.low -> Place.INSIDE
        sleptWell -> Place.BELOW
        else -> Place.BELOW_TIRED
    }
}

/** The whole idea in one drawing to play with: the night sets the range, the day moves the bubble. */
@Composable
internal fun IntroScreen(onNext: () -> Unit, finish: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    var sleptWell by rememberSaveable { mutableStateOf(true) }
    var load by rememberSaveable { mutableDoubleStateOf(6.0) }
    // Someone who has moved the bubble needs no hint any more.
    var wasDragged by rememberSaveable { mutableStateOf(false) }
    var isUntouched by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        val isRead = context.getSystemService<AccessibilityManager>()?.isTouchExplorationEnabled == true
        if (isRead || context.reducesMotion()) return@LaunchedEffect
        // Shows once, unasked, that the bubble moves.
        delay(1800)
        if (isUntouched) load = 49.0
        isUntouched = false
    }
    StepScreen(
        "Equilibrium", stage = Unit, showsBack = false,
        actions = {
            PrimaryButton("Connect my data", onNext)
            DemoButton(finish)
        },
    ) {
        Opening("Know when to push and when to rest", "Sleep sets the two lines. Moving pushes the bubble. Land in between.")
        HeroVial(
            introReading(load, sleptWell), "welcome", Modifier.padding(top = 8.dp),
            bubbleWord = if (wasDragged) null else "‹ Drag ›",
            onDrag = {
                if (introPlace(it, sleptWell) != introPlace(load, sleptWell)) view.tick()
                isUntouched = false
                wasDragged = true
                load = it
            },
        )
        Crossfade(introPlace(load, sleptWell), animationSpec = tween(200), label = "place") { shown ->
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
            listOf(true to "Slept well", false to "Slept badly"), sleptWell,
            {
                isUntouched = false
                sleptWell = it
            },
            Modifier.padding(start = margin, end = margin, top = 16.dp, bottom = 24.dp),
        )
    }
}
