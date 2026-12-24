package com.hussainn7.equilibrium.ui.settings.data

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.data.SyncProgress
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.ThatFits
import com.hussainn7.equilibrium.ui.design.inDp
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.shell.LocalApp

/** One line per kind of data: what it is, and on how many days there is some. */
@Composable
fun FoundList(found: FoundData, access: Access?) {
    val today = LocalApp.current.today
    Column {
        found.kinds.forEachIndexed { i, kind ->
            if (i > 0) Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
            ValueLine(kind.metric.title, amount(kind, today, access?.shares(kind.metric) ?: true), isThere = kind.days > 0)
        }
    }
}

/** A name and a few words about it, below each other when they don't fit side by side. */
@Composable
fun ValueLine(name: String, words: String, isThere: Boolean = true) {
    val color = if (isThere) palette.ink else palette.ink2
    val weight = if (isThere) 600 else 500
    ThatFits(
        {
            Row(Modifier.fillMaxWidth()) {
                Text(name, Role.ROW, Modifier.alignByBaseline(), color = color)
                Spacer(Modifier.width(16.dp).weight(1f))
                Text(words, Role.LABEL, Modifier.alignByBaseline(), color = color, weight = weight)
            }
        },
        {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, Role.ROW, color = color)
                Text(words, Role.LABEL, color = color, weight = weight)
            }
        },
        modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp).semantics(mergeDescendants = true) {},
    )
}

/** How far a sync has come: one line per kind of data, longer once it is in. */
@Composable
fun SyncScale(progress: SyncProgress?, modifier: Modifier = Modifier) {
    val colors = palette
    val words = progressWords(progress)
    val total = (progress?.total ?: 12).coerceAtLeast(2)
    val done = animateFloatAsState((progress?.done ?: 0).toFloat(), tween(360), label = "sync")
    Column(
        modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = words
            liveRegion = LiveRegionMode.Polite
        },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Canvas(Modifier.fillMaxWidth().height(26.dp)) {
            inDp { width, height ->
                for (i in 0 until total) {
                    val rise = (done.value - i).coerceIn(0f, 1f)
                    val length = 11 + 15 * rise
                    val line = 1.2f + 1.2f * rise
                    val x = 1.2f + i * (width - 2.4f) / (total - 1)
                    drawRect(if (rise > 0) colors.ink else colors.tick, Offset(x - line / 2, height - length), Size(line, length))
                }
            }
        }
        Text(words, Role.LABEL, color = colors.ink2)
    }
}
