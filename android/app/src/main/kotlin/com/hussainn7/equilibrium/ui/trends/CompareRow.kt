package com.hussainn7.equilibrium.ui.trends

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.LineRow
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.pressable

/** Picks a second value to put under the first. */
@Composable
fun CompareRow(options: List<TrendMeasure>, chosen: TrendMeasure?, onChoose: (TrendMeasure?) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        LineRow(chosen?.let { "Compared with ${it.word}" } ?: "Compare with …", { isOpen = true }, showsArrow = false) {
            Icon(IconKind.DOWN, color = palette.tick)
        }
        DropdownMenu(
            isOpen, { isOpen = false }, Modifier.border(1.dp, palette.line, menuShape), DpOffset(margin, 0.dp),
            shape = menuShape, containerColor = palette.lit, tonalElevation = 0.dp, shadowElevation = 6.dp,
        ) {
            for (option in options + null) {
                Row(
                    Modifier.fillMaxWidth().pressable({
                        isOpen = false
                        onChoose(option)
                    }).semantics { selected = option == chosen }.defaultMinSize(minWidth = 220.dp, minHeight = 48.dp)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(option?.label ?: "Nothing", Role.ROW, weight = if (option == chosen) 650 else 500)
                    Spacer(Modifier.width(16.dp).weight(1f))
                    if (option == chosen) Icon(IconKind.CHECK, scale = 0.8f)
                }
            }
        }
    }
}

private val menuShape = RoundedCornerShape(9.dp)
