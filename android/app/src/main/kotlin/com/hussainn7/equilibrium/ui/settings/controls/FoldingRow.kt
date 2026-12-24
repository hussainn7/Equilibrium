package com.hussainn7.equilibrium.ui.settings.controls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.hussainn7.equilibrium.ui.design.LineRow

/** A row that opens in place, below itself. */
@Composable
fun FoldingRow(title: String, detail: String?, isOpen: Boolean, onToggle: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.inViewOnceOpen(isOpen)) {
        LineRow(
            title, onToggle, Modifier.semantics { stateDescription = if (isOpen) "Open" else "Closed" }, detail, showsArrow = false,
        ) { OpenMark(isOpen) }
        AnimatedVisibility(
            isOpen, enter = expandVertically(tween(OPENING.toInt())) + fadeIn(tween(200, 50)),
            exit = shrinkVertically(tween(OPENING.toInt())) + fadeOut(tween(120)),
        ) { Column(Modifier.fillMaxWidth(), content = content) }
    }
}
