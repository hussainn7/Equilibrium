package com.hussainn7.equilibrium.ui.settings.data

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text

/** Kinds of data that were left out, what that means, and the way to change it. */
@Composable
fun RefusedPart(access: Access) {
    val ask = rememberExtraRequest()
    if (!access.sharesData) return
    refusedWords(access.refused)?.let { Missing("Not shared", it, "Share more") { ask(access.wanted.data) } }
}

/** What Android asks for apart from the data itself and hasn't been allowed. */
@Composable
fun ExtrasPart(access: Access) {
    val ask = rememberExtraRequest()
    if (!access.sharesData || access.extras.isEmpty()) return
    val (title, text, action) = when {
        access.lacksHistory && access.lacksBackground -> Triple(
            "Still to allow",
            "Health Connect only shows the last 30 days, and new data is only read while Equilibrium is open. Widgets wait until then.",
            "Allow both",
        )
        access.lacksHistory -> Triple(
            "Older days", "Health Connect only shows the last 30 days. With older ones, your usual is known from the start.",
            "Allow older days",
        )
        else -> Triple(
            "While the app is closed", "New data is only read while Equilibrium is open, so widgets wait until then.",
            "Allow reading in the background",
        )
    }
    Missing(title, text, action) { ask(access.extras) }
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
