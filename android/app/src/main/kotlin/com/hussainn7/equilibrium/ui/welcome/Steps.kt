package com.hussainn7.equilibrium.ui.welcome

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import com.hussainn7.equilibrium.R
import com.hussainn7.equilibrium.data.health.FITBIT
import com.hussainn7.equilibrium.data.health.HealthConnectAccess
import com.hussainn7.equilibrium.data.health.HealthStatus
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.settings.controls.Directions
import com.hussainn7.equilibrium.ui.settings.controls.FoldingRow
import com.hussainn7.equilibrium.ui.settings.controls.Notice
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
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
        HealthConnectMark(Modifier.padding(start = margin, top = 18.dp))
        Opening("Two quick steps", "Google Health hands your data to Health Connect. Equilibrium reads it there.")
        EngravedRule()
        Part("1. In Google Health") { InGoogleHealth("Allow everything.") }
        if (status == HealthStatus.NEEDS_UPDATE) NewerHealthConnect() else Here()
        More("What’s missing this way") {
            SmallPrint("Blood oxygen. Google Health doesn’t pass it on, so that one stays empty.")
        }
    }
    if (isFirstRun) OtherPhone(finish)
    More("Your data stays on this phone") {
        SmallPrint(
            "No account, no server, no ads, no tracking. If you connect an online AI yourself, the app asks first and shows you " +
                "exactly what it sends.",
        )
    }
}

@Composable
private fun Here() = Part("2. Here") {
    Directions("Tap **Allow reading** below, then **Allow all**. Android asks a second time, for older days. Allow that too.")
}

/** The logo Health Connect is known by. It belongs on white. */
@Composable
private fun HealthConnectMark(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(11.dp)
    Image(
        painterResource(R.drawable.health_connect), contentDescription = null,
        modifier.size(48.dp).background(Color.White, shape).border(1.dp, palette.line, shape).padding(7.dp),
    )
}

/** For what only some people want to read. */
@Composable
private fun More(title: String, content: @Composable () -> Unit) {
    var isOpen by rememberSaveable(title) { mutableStateOf(false) }
    Column {
        FoldingRow(title, detail = null, isOpen, { isOpen = !isOpen }) {
            Column(Modifier.padding(start = margin, end = margin, top = 2.dp, bottom = 24.dp)) { content() }
        }
        EngravedRule()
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
    // The icon as it is on this phone, so that it's the one to look for.
    val icon = remember(context) { if (isInstalled) context.packageManager.getApplicationIcon(FITBIT).toBitmap().asImageBitmap() else null }
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            icon?.let { Image(it, contentDescription = null, Modifier.size(48.dp)) }
            Column(Modifier.weight(1f)) {
                Directions("**Connections**, then **Partner apps**. Under **Sync your favorite health apps**, tap **Set up**. $end")
            }
        }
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
    More("Coming from another phone?") {
        Column {
            Text("Add the file you exported there. You can still connect later.", Role.REASON)
            QuietButton(if (import.isWorking) "Adding the file" else "Add a file", { import.choose() }, enabled = !import.isWorking)
            import.remark?.let { Notice(it) }
        }
    }
}
