package com.hussainn7.equilibrium.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Side margin of every screen. */
val margin = 24.dp

/** The screen: lit at the top, enamel from 300 dp down. */
@Composable
fun Modifier.enamel(): Modifier {
    val colors = palette
    return drawBehind {
        drawRect(colors.enamel)
        val end = 360.dp.toPx()
        drawRect(Brush.verticalGradient(listOf(colors.lit, colors.enamel), 0f, end), size = Size(size.width, end))
    }
}

/** Separates sections. Use it instead of a card. */
@Composable
fun EngravedRule(modifier: Modifier = Modifier) {
    val colors = palette
    Spacer(
        modifier.fillMaxWidth().height(2.dp).drawBehind {
            drawRect(colors.line, size = Size(size.width, 1.dp.toPx()))
            drawRect(colors.lineHighlight, Offset(0f, 1.dp.toPx()), Size(size.width, 1.dp.toPx()))
        },
    )
}

/**
 * A stretch of a screen: a title, a few words on the right, the content, and an engraved
 * rule below. There are no cards.
 */
@Composable
fun Part(title: String, modifier: Modifier = Modifier, trailing: String = "", content: @Composable ColumnScope.() -> Unit) = Part(modifier) {
    // Side by side when both fit, below each other with large text.
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, Role.SECTION, Modifier.alignByBaseline().padding(end = 12.dp).semantics { heading() })
        if (trailing.isNotEmpty()) Text(trailing, Role.LABEL, Modifier.alignByBaseline(), color = palette.ink2)
    }
    content()
}

/** The same for content that brings its own title, or needs none. */
@Composable
fun Part(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(start = margin, end = margin, top = 22.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp), content = content,
        )
        EngravedRule()
    }
}

/** A row that leads somewhere, 60 dp high. */
@Composable
fun LineRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    showsArrow: Boolean = true,
    isEnabled: Boolean = true,
    accessory: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().pressable(onClick, enabled = isEnabled).defaultMinSize(minHeight = 60.dp).padding(horizontal = margin, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, Role.ROW, weight = 600)
            if (detail != null) Text(detail, Role.ROW, color = palette.ink2)
        }
        accessory()
        if (showsArrow) Icon(IconKind.RIGHT, color = palette.tick)
    }
}

/** For rows and values that open something. Shows the press without a ripple or a box. */
@Composable
fun Modifier.pressable(onClick: () -> Unit, label: String? = null, enabled: Boolean = true): Modifier {
    val source = remember { MutableInteractionSource() }
    val isPressed by source.collectIsPressedAsState()
    val color by animateColorAsState(if (isPressed) palette.recess.copy(alpha = 0.5f) else Color.Transparent, tween(120), label = "press")
    return clickable(source, indication = null, enabled = enabled, onClickLabel = label, role = SemanticsRole.Button, onClick = onClick)
        .drawBehind { drawRect(color) }
}

/** The key under a chart. Wraps when the text is large. TalkBack hears the chart itself. */
@Composable
fun ChartKey(vararg items: Pair<KeyMark, String>, modifier: Modifier = Modifier) {
    FlowRow(modifier.clearAndSetSemantics {}, Arrangement.spacedBy(20.dp), Arrangement.spacedBy(8.dp)) {
        for ((mark, label) in items) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KeyMark(mark)
                Spacer(Modifier.width(8.dp))
                Text(label, Role.AXIS, color = palette.ink2)
            }
        }
    }
}

// Controls

/** One per screen, for the step that leads on. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val source = remember { MutableInteractionSource() }
    val isPressed by source.collectIsPressedAsState()
    Box(
        modifier.fillMaxWidth()
            .alpha(if (isPressed) 0.8f else 1f)
            .background(palette.ink.copy(alpha = if (enabled) 1f else 0.4f), RoundedCornerShape(9.dp))
            .clickable(source, indication = null, enabled = enabled, role = SemanticsRole.Button, onClick = onClick)
            .defaultMinSize(minHeight = 54.dp).padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, Role.ROW, color = palette.enamel, weight = 600, align = TextAlign.Center) }
}

/** Everything else: blue words without a box, 48 dp high. */
@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = palette.steel, enabled: Boolean = true) {
    val source = remember { MutableInteractionSource() }
    val isPressed by source.collectIsPressedAsState()
    Box(
        modifier.alpha(if (!enabled) 0.4f else if (isPressed) 0.55f else 1f)
            .clickable(source, indication = null, enabled = enabled, role = SemanticsRole.Button, onClick = onClick)
            .defaultMinSize(minHeight = 48.dp),
        contentAlignment = Alignment.CenterStart,
    ) { Text(text, Role.ROW, color = color, weight = 600) }
}

/** An answer to pick, such as a note about yesterday. */
@Composable
fun Chip(text: String, isOn: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier.clip(shape)
            .background(if (isOn) palette.ink else palette.lit)
            .border(1.dp, if (isOn) palette.ink else palette.line, shape)
            .toggleable(isOn, role = SemanticsRole.Checkbox) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onChange(it)
            }
            .defaultMinSize(minHeight = 48.dp).padding(PaddingValues(horizontal = 14.dp, vertical = 10.dp)),
        contentAlignment = Alignment.Center,
    ) { Text(text, Role.LABEL, color = if (isOn) palette.enamel else palette.ink, weight = 600) }
}

/** Week, Month, Year. */
@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val colors = palette
    val index = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val position by animateFloatAsState(index.toFloat(), tween(200), label = "segment")
    Row(
        modifier.fillMaxWidth().background(colors.recess2, RoundedCornerShape(9.dp)).padding(3.dp).drawBehind {
            val width = size.width / options.size
            val corner = 7.dp.toPx()
            drawRoundRect(
                colors.lit, Offset(position * width, 0f), Size(width, size.height), CornerRadius(corner),
            )
        },
    ) {
        for ((value, label) in options) {
            val isOn = value == selected
            Box(
                Modifier.weight(1f).selectable(
                    isOn, interactionSource = remember { MutableInteractionSource() }, indication = null, role = SemanticsRole.Tab,
                ) {
                    if (!isOn) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSelect(value)
                }.defaultMinSize(minHeight = 42.dp).padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, Role.LABEL, color = if (isOn) colors.ink else colors.ink2, weight = 600, maxLines = 1) }
        }
    }
}
