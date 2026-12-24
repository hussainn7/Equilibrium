package com.hussainn7.equilibrium.ui.settings.data

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text

/** What hasn't been allowed, what that means, and the way to change it. Nothing when all is well. */
@Composable
fun AccessParts(access: Access) {
    val ask = rememberExtraRequest()
    if (!access.sharesData) return
    refusedWords(access.refused)?.let { Missing("Not shared", it, "Share more") { ask(access.wanted.data) } }
    if (access.lacksHistory) {
        Missing(
            "Older days", "Health Connect only shows the last 30 days. With older ones, your usual is known from the start.",
            "Allow older days",
        ) { ask(access.wanted.history) }
    }
    if (access.lacksBackground) {
        Missing(
            "While the app is closed", "New data is only read while Equilibrium is open, so widgets wait until then.",
            "Allow reading in the background",
        ) { ask(access.wanted.background) }
    }
}

@Composable
private fun Missing(title: String, text: String, action: String, onClick: () -> Unit) {
    Part(title) {
        Column {
            Text(text, Role.REASON)
            QuietButton(action, onClick)
        }
    }
}
