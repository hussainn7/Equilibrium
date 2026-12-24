package com.hussainn7.equilibrium.ui.settings.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
import com.hussainn7.equilibrium.ui.settings.controls.Statements
import com.hussainn7.equilibrium.ui.shell.DetailScreen
import com.hussainn7.equilibrium.ui.shell.browse

/** docs/SCORES.md in plain words, with the way to the formulas. */
@Composable
fun ScoresPage() {
    val context = LocalContext.current
    DetailScreen("How the scores work") {
        Opening(
            "You, compared with you",
            "Every score is a short formula. The app compares each night with your last 30, never with other people. No AI is involved.",
        )
        EngravedRule()
        Part("Recovery, 1 to 99") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("How last night compares with your usual. Four things count:", Role.REASON)
                Statements("Heart rate variability, 40%", "Resting heart rate, 25%", "Sleep, 25%", "Breathing rate, 10%")
                SmallPrint("If one is missing, the others share its part. From 65 on it counts as high, below 45 as low.")
            }
        }
        Paragraph(
            "Load, 0 to 100",
            "How much work your heart did. Each minute counts more, the closer your heart gets to its maximum. Every further point " +
                "is harder to earn, so 100 is out of reach.",
        )
        Paragraph(
            "Balance",
            "Today’s range follows your average load of the last 28 days. After a good night it sits higher, after a poor one " +
                "lower. It is about 18 points wide.",
        )
        Paragraph(
            "Sleep, 0 to 100",
            "The time you slept, naps included, as a share of what you needed. Your need grows by up to an hour after short nights.",
        )
        Paragraph(
            "Vitals",
            "Five values, each against your usual range. The app only speaks up when two are outside on the same day, or one is on " +
                "two days in a row.",
        )
        QuietButton(
            "Read the exact formulas", { context.browse("$SOURCE/blob/main/docs/SCORES.md") },
            Modifier.padding(horizontal = margin, vertical = 12.dp),
        )
    }
}
