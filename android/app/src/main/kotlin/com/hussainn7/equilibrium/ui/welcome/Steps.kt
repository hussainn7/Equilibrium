package com.hussainn7.equilibrium.ui.welcome

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.hussainn7.equilibrium.data.health.FITBIT
import com.hussainn7.equilibrium.data.health.HealthConnectAccess
import com.hussainn7.equilibrium.data.health.HealthStatus
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.settings.controls.Directions
import com.hussainn7.equilibrium.ui.settings.controls.Notice
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
import com.hussainn7.equilibrium.ui.settings.controls.Statements
import com.hussainn7.equilibrium.ui.settings.files.rememberFileImport
import com.hussainn7.equilibrium.ui.shell.open

/** What to do in the Google Health app and what to do here. */
@Composable
internal fun Steps(status: HealthStatus?, isFirstRun: Boolean, finish: () -> Unit) {
    if (status == HealthStatus.MISSING) {
        Opening(
            "This phone has no Health Connect",
            "Equilibrium reads your data from there. It comes with Android 14 and later, can be installed on Android 9 to 13, and " +
                "doesn’t work in a work profile.",
            isNews = true,
        )
        EngravedRule()
    } else {
        Opening(
            "Two steps to your data",
            "Your band keeps syncing with the Google Health app, as it does now. That app passes a copy to Health Connect on this " +
                "phone, and Equilibrium reads it there.",
        )
        EngravedRule()
        Part("1. In the Google Health app") { InGoogleHealth("Allow everything it asks for.") }
        if (status == HealthStatus.NEEDS_UPDATE) NewerHealthConnect() else Here()
    }
    if (isFirstRun) OtherPhone(finish)
    Part("What stays on this phone") {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Statements("Your data and every score made from it", "Your notes")
            SmallPrint(
                "There is no account and no server, no ads and no tracking. Nobody else sees your numbers, unless you connect an " +
                    "online AI yourself. The app then asks first and shows you the exact text.",
            )
        }
    }
}

@Composable
private fun Here() = Part("2. Here") {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Directions(
            "Tap **Allow reading** below and turn on **Allow all**. Android then asks once more, for older days and for reading while " +
                "the app is closed.",
        )
        SmallPrint(
            "Equilibrium only reads and never changes anything there. Google Health doesn’t pass on blood oxygen, so that one stays empty.",
        )
    }
}

@Composable
private fun NewerHealthConnect() {
    val context = LocalContext.current
    val isInstalled = remember(context) { HealthConnectAccess.isInstalled(context) }
    Part("2. On this phone") {
        Text(
            if (isInstalled) {
                "Health Connect is too old here. Update it from the store, then come back."
            } else {
                "Health Connect isn’t installed yet. It’s free and made by Google. Get it from the store, then come back."
            },
            Role.REASON,
        )
    }
}

/** The way through the menus of Google Health, and into that app. */
@Composable
internal fun InGoogleHealth(end: String) {
    val context = LocalContext.current
    val isInstalled = remember(context) { context.packageManager.getLaunchIntentForPackage(FITBIT) != null }
    Column {
        Directions(
            "Open **Connections**, then **Partner apps**. Under **Sync your favorite health apps**, tap **Set up**. $end",
        )
        QuietButton(if (isInstalled) "Open Google Health" else "Get Google Health", { context.openGoogleHealth() })
    }
}

/** It kept the name of the Fitbit app it once was. */
private fun Context.openGoogleHealth() = open(
    packageManager.getLaunchIntentForPackage(FITBIT)
        ?: Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$FITBIT".toUri()),
)

@Composable
private fun OtherPhone(finish: () -> Unit) {
    val import = rememberFileImport(onAdded = finish)
    Part("Coming from another phone?") {
        Column {
            Text("Add the file you exported there. You can still connect later.", Role.REASON)
            QuietButton(if (import.isWorking) "Adding the file" else "Add a file", { import.choose() }, enabled = !import.isWorking)
            import.remark?.let { Notice(it) }
        }
    }
}
