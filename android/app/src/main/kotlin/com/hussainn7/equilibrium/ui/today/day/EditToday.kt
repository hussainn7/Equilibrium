package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.tick
import com.hussainn7.equilibrium.ui.shell.EnamelSheet
import com.hussainn7.equilibrium.ui.shell.SheetHeader
import kotlin.math.roundToInt
import com.hussainn7.equilibrium.ui.design.Role as Type

/** Which parts Today shows, and in which order. */
@Composable
fun EditToday(layout: TodayLayout, onChange: (TodayLayout) -> Unit, onDismiss: () -> Unit) {
    EnamelSheet(onDismiss) { close ->
        SheetHeader("Edit Today", close, note = "Tap to show or hide. Drag to change the order.")
        EngravedRule()
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            // Kept here as well, so that a row follows the finger without waiting for the disk.
            var current by remember { mutableStateOf(layout) }
            Parts(current) {
                current = it
                onChange(it)
            }
            Box(Modifier.padding(bottom = 12.dp).navigationBarsPadding())
        }
    }
}

/** Rows of one height, each placed by its position in the list. The one under the finger floats. */
@Composable
private fun Parts(layout: TodayLayout, onChange: (TodayLayout) -> Unit) {
    val view = LocalView.current
    val rowHeight = with(LocalDensity.current) { maxOf(58.dp, 24.sp.toDp() + 30.dp) }
    val pixels = with(LocalDensity.current) { rowHeight.toPx() }
    val current by rememberUpdatedState(layout)
    val change by rememberUpdatedState(onChange)
    var dragged by remember { mutableStateOf<TodayPart?>(null) }
    var top by remember { mutableFloatStateOf(0f) }

    fun move(part: TodayPart, to: Int) {
        view.tick()
        change(current.moved(part, to))
    }

    Box(Modifier.fillMaxWidth().height(rowHeight * layout.items.size)) {
        for (item in layout.items) key(item.part) {
            val index = layout.items.indexOf(item)
            val isDragged = dragged == item.part
            val place by animateFloatAsState(
                if (isDragged) top else index * pixels, if (isDragged) snap() else tween(180), label = "place",
            )
            val handle = Modifier.pointerInput(item.part, pixels) {
                detectVerticalDragGestures(
                    onDragStart = {
                        top = current.items.indexOfFirst { it.part == item.part } * pixels
                        dragged = item.part
                        view.tick()
                    },
                    onDragEnd = { dragged = null },
                    onDragCancel = { dragged = null },
                ) { change, by ->
                    change.consume()
                    top = (top + by).coerceIn(0f, (current.items.size - 1) * pixels)
                    val target = (top / pixels).roundToInt()
                    if (current.items[target].part != item.part) move(item.part, target)
                }
            }
            PartRow(
                item, isDragged,
                Modifier.height(rowHeight).zIndex(if (isDragged) 1f else 0f).graphicsLayer { translationY = place }.semantics {
                    customActions = listOfNotNull(
                        CustomAccessibilityAction("Move up") { move(item.part, index - 1).let { true } }.takeIf { index > 0 },
                        CustomAccessibilityAction("Move down") { move(item.part, index + 1).let { true } }.takeIf { index < layout.items.lastIndex },
                    )
                },
                handle,
            ) {
                view.tick()
                onChange(layout.toggled(item.part))
            }
        }
    }
}

@Composable
private fun PartRow(item: TodayLayout.Item, isDragged: Boolean, modifier: Modifier, handle: Modifier, onToggle: () -> Unit) {
    val color = if (item.isShown) palette.ink else palette.ink2
    Column(modifier.fillMaxWidth().background(if (isDragged) palette.lit else palette.enamel)) {
        if (isDragged) EngravedRule()
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).fillMaxHeight()
                    .toggleable(item.isShown, remember { MutableInteractionSource() }, null, role = Role.Switch) { onToggle() }
                    .semantics { stateDescription = if (item.isShown) "Shown" else "Hidden" }.padding(start = margin),
                Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
            ) {
                Icon(IconKind.CHECK, Modifier.alpha(if (item.isShown) 1f else 0f))
                Text(item.part.title, Type.ROW, Modifier.weight(1f), color = color, weight = 600, maxLines = 1)
                if (!item.isShown) Text("Hidden", Type.LABEL, color = palette.ink2, maxLines = 1)
            }
            Box(handle.width(68.dp).fillMaxHeight(), contentAlignment = Alignment.Center) { Icon(IconKind.HANDLE, color = palette.tick) }
        }
        EngravedRule()
    }
}
