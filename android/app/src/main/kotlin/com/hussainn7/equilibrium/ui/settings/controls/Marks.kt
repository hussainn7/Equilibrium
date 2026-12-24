package com.hussainn7.equilibrium.ui.settings.controls

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.Chip
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Segments
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.inDp
import com.hussainn7.equilibrium.ui.design.isLargeText
import com.hussainn7.equilibrium.ui.design.keepingLastWords
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.reducesMotion
import kotlin.math.PI
import kotlin.math.sin

/** Three lines that rise in turn while the app waits for something. */
@Composable
fun WorkingMark(modifier: Modifier = Modifier, color: Color = palette.ink2) {
    val context = LocalContext.current
    val isStill = remember(context) { context.reducesMotion() }
    val turn = rememberInfiniteTransition(label = "working")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "turn")
    Canvas(modifier.size(16.dp)) {
        val now = if (isStill) 0.35f else turn.value
        inDp { _, height ->
            for (i in 0..2) {
                val length = 5 + 4.5f * (sin((now - i * 0.16f) * 2 * PI.toFloat()) + 1)
                drawRect(color, Offset(1f + i * 6, height - length), Size(1.8f, length))
            }
        }
    }
}

/** A few words in an outline, next to a name. */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier) {
    Text(
        text, Role.AXIS, modifier.border(1.dp, palette.tick, RoundedCornerShape(5.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
        color = palette.ink2, weight = 600, maxLines = 1,
    )
}

/** At the end of a row that opens in place. */
@Composable
fun OpenMark(isOpen: Boolean) {
    val turn = animateFloatAsState(if (isOpen) 180f else 0f, tween(250), label = "open")
    Icon(IconKind.DOWN, Modifier.graphicsLayer { rotationZ = turn.value }, color = palette.tick)
}

/** At the end of a row that leads out of the app. */
@Composable
fun OutMark() = Icon(IconKind.OUT, color = palette.tick)

/**
 * Something that went wrong, said calmly. The line on the left keeps it apart from the text
 * around it without a colour for "bad".
 */
@Composable
fun Notice(text: String, modifier: Modifier = Modifier) {
    val ink = palette.ink
    Text(
        text, Role.ROW,
        modifier.fillMaxWidth().drawBehind { drawRect(ink, size = Size(2.4.dp.toPx(), size.height)) }.padding(start = 14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** Asks once more in place, so a slip of the finger does nothing. */
@Composable
fun ConfirmButton(title: String, explanation: String, onConfirm: () -> Unit, modifier: Modifier = Modifier) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    AnimatedContent(
        isAsking, modifier.fillMaxWidth().inViewOnceOpen(isAsking), label = "confirm",
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
    ) { asks ->
        if (!asks) {
            Row { QuietButton(title, { isAsking = true }) }
            return@AnimatedContent
        }
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(explanation.keepingLastWords, Role.ROW, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                QuietButton(
                    title,
                    {
                        isAsking = false
                        onConfirm()
                    },
                    color = palette.ink,
                )
                QuietButton("Keep it", { isAsking = false })
            }
        }
    }
}

/** The segmented control. With large text its words don't fit side by side, so they become chips. */
@Composable
fun <T> Choices(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    if (!isLargeText) {
        Segments(options, selected, onSelect, modifier)
        return
    }
    FlowRow(modifier, Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
        for ((value, label) in options) Chip(label, value == selected, { onSelect(value) })
    }
}
