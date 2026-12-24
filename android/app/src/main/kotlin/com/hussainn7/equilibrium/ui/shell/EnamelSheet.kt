package com.hussainn7.equilibrium.ui.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import kotlinx.coroutines.launch
import com.hussainn7.equilibrium.ui.design.Role as Type

/**
 * What comes up from below, in the look of the app.
 *
 * @param onDismiss called once the sheet is out of sight.
 * @param content gets a function that lets the sheet slide away. It reaches the lower edge of the
 *   screen and keeps its own end clear of the gesture bar, as pages do.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnamelSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val bars = ModalBottomSheetProperties(isAppearanceLightStatusBars = !palette.isDark, isAppearanceLightNavigationBars = !palette.isDark)
    // On its side a phone is wider than the sheet, so the camera is next to it and not in it.
    val window = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val beside = PaddingValues(horizontal = ((window - WIDTH) / 2).coerceAtLeast(0.dp))
    ModalBottomSheet(
        onDismiss, sheetState = state, sheetMaxWidth = WIDTH, containerColor = palette.enamel, shape = RectangleShape, dragHandle = null,
        properties = bars, contentWindowInsets = { WindowInsets.statusBars },
    ) {
        Column(Modifier.consumeWindowInsets(beside)) {
            content { scope.launch { state.hide() }.invokeOnCompletion { if (!state.isVisible) onDismiss() } }
        }
    }
}

/** As wide as a page, so that everything in it lines up. */
private val WIDTH = 600.dp

/** Title, one line of help and a way out. */
@Composable
fun SheetHeader(title: String, onClose: () -> Unit, modifier: Modifier = Modifier, note: String? = null) {
    Row(modifier.page().padding(start = margin, end = 12.dp, top = 14.dp, bottom = 12.dp)) {
        Column(Modifier.weight(1f).padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, Type.SECTION, Modifier.semantics { heading() })
            if (note != null) Text(note, Type.LABEL, color = palette.ink2)
        }
        Box(
            Modifier.size(48.dp).clickable(null, indication = null, role = Role.Button, onClick = onClose)
                .semantics { contentDescription = "Close" },
            contentAlignment = Alignment.Center,
        ) { Icon(IconKind.CLOSE) }
    }
}
