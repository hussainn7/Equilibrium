package com.hussainn7.equilibrium.ui.welcome

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.data.SyncMetric
import com.hussainn7.equilibrium.core.engine.Baseline
import com.hussainn7.equilibrium.data.health.HealthConnectAccess
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.settings.controls.AgeDial
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.RowSection
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
import com.hussainn7.equilibrium.ui.settings.data.Access
import com.hussainn7.equilibrium.ui.settings.data.ExtrasPart
import com.hussainn7.equilibrium.ui.settings.data.FoundData
import com.hussainn7.equilibrium.ui.settings.data.FoundList
import com.hussainn7.equilibrium.ui.settings.data.RefusedPart
import com.hussainn7.equilibrium.ui.shell.open

/** What the first sync brought, and the one question the app has. */
@Composable
internal fun FoundParts(found: FoundData, access: Access?, asksAge: Boolean) {
    val sharesSleep = access?.shares(SyncMetric.SLEEP) ?: true
    Opening(foundTitle(found.nights, sharesSleep), foundWords(found.nights, sharesSleep), isNews = true)
    EngravedRule()
    access?.let { RefusedPart(it) }
    if (asksAge) {
        RowSection(
            "How old are you?",
            "Optional. The app estimates your maximum heart rate from it, and measures your load against that.",
        ) {
            Column(Modifier.padding(top = 14.dp, bottom = 20.dp)) { AgeDial(isAssumed = true) }
        }
    }
    access?.let { ExtrasPart(it) }
    Part("What was found", trailing = "Last 90 days") { FoundList(found, access) }
    SmallPrint(
        "Something missing that should be there? In Google Health, open Connections, then Partner apps, and check that everything is allowed.",
        Modifier.padding(horizontal = margin, vertical = 22.dp),
    )
}

internal fun foundTitle(nights: Int, sharesSleep: Boolean = true): String = when {
    nights == 1 -> "One night found"
    nights > 1 -> "$nights nights found"
    sharesSleep -> "No nights yet"
    else -> "Your sleep is missing"
}

/** Comparing starts at three nights, as in `Stats.baseline`. */
internal fun foundWords(nights: Int, sharesSleep: Boolean = true): String = when {
    nights == 0 && !sharesSleep -> "The rest of your data is there. Sleep is the one thing the app can’t do without."
    nights == 0 -> "The rest of your data is there. Recovery starts after the first night with your band on."
    nights < 3 -> "After three nights the app starts to compare, and after five it knows your usual."
    nights < Baseline.RELIABLE_COUNT -> "The app can already compare. After five nights it knows your usual."
    else -> "Enough to know your usual. From now on, every day is compared with that."
}

/** @param onStart opens the app without data; only during the first run. */
@Composable
internal fun NothingFound(onStart: (() -> Unit)?) {
    val context = LocalContext.current
    Opening(
        "Nothing found yet", "Equilibrium may read now, but there is nothing in Health Connect. Google Health has to pass it on first.",
        isNews = true,
    )
    EngravedRule()
    Part("In the Google Health app") { InGoogleHealth("The first transfer can take a while.") }
    Part("What Health Connect holds") {
        Column {
            Text("It lists every app that puts something in, and how much there is.", Role.REASON)
            QuietButton("Open Health Connect", { context.open(HealthConnectAccess.manageIntent()) })
        }
    }
    if (onStart != null) {
        Part("New band?") {
            Column {
                Text("Then there is nothing to do. The first night fills the app in.", Role.REASON)
                QuietButton("Start without data", onStart)
            }
        }
    }
}
