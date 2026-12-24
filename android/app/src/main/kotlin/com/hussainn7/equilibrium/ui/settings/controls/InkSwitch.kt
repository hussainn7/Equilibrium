package com.hussainn7.equilibrium.ui.settings.controls

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.inDp
import com.hussainn7.equilibrium.ui.design.isLargeText
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.tick
import androidx.compose.ui.semantics.Role as SemanticsRole

/** A row with a switch and a line on what it does. */
@Composable
fun SwitchRow(title: String, detail: String, isOn: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val view = LocalView.current
    val source = remember { MutableInteractionSource() }
    val isPressed by source.collectIsPressedAsState()
    val press by animateColorAsState(if (isPressed) palette.recess.copy(alpha = 0.5f) else Color.Transparent, tween(120), label = "press")
    val row = modifier.fillMaxWidth()
        .toggleable(isOn, source, indication = null, role = SemanticsRole.Switch) {
            view.tick()
            onChange(it)
        }
        .drawBehind { drawRect(press) }
        .padding(horizontal = margin, vertical = 14.dp)
    val words = @Composable { words: Modifier ->
        Column(words, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, Role.ROW, weight = 600)
            Text(detail, Role.LABEL, color = palette.ink2)
        }
    }
    if (isLargeText) {
        Column(row, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            words(Modifier)
            InkSwitch(isOn)
        }
    } else {
        Row(row, Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            words(Modifier.weight(1f))
            InkSwitch(isOn)
        }
    }
}

/**
 * A switch in the manner of the segmented control: a square key that slides to the side that
 * applies. On is ink, because yellow means a range and blue means you.
 */
@Composable
private fun InkSwitch(isOn: Boolean, modifier: Modifier = Modifier) {
    val colors = palette
    val at = animateFloatAsState(if (isOn) 1f else 0f, tween(200), label = "switch")
    val track = animateColorAsState(if (isOn) colors.ink else colors.recess2, tween(200), label = "track")
    val key = animateColorAsState(if (isOn) colors.enamel else colors.ink2, tween(200), label = "key")
    Canvas(modifier.size(54.dp, 32.dp)) {
        inDp { width, height ->
            drawRoundRect(track.value, size = Size(width, height), cornerRadius = CornerRadius(9f))
            if (!isOn) {
                drawRoundRect(colors.tick, Offset(0.5f, 0.5f), Size(width - 1, height - 1), CornerRadius(8.5f), Stroke(1f))
            }
            val left = 5 + at.value * (width - 32)
            drawRoundRect(key.value, Offset(left, 5f), Size(22f, 22f), CornerRadius(6f))
            drawRect(colors.ink.copy(alpha = at.value), Offset(left + 9.8f, 11.5f), Size(2.4f, 9f))
        }
    }
}
