package com.hussainn7.equilibrium.ui.ask

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.ai.Prompts
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.LargestText
import com.hussainn7.equilibrium.ui.design.isLargeText
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.settings.controls.Entry
import com.hussainn7.equilibrium.ui.settings.controls.Sunken
import com.hussainn7.equilibrium.ui.settings.controls.oneParagraph
import com.hussainn7.equilibrium.ui.shell.page

/** The line for a question of one's own, always at the bottom. */
@Composable
internal fun AskField(draft: TextFieldState, isWriting: Boolean, onSend: () -> Unit, onStop: () -> Unit) {
    val focus = LocalFocusManager.current
    val limit = remember { oneParagraph(Prompts.LONGEST_QUESTION) }
    val isEmpty = draft.text.isBlank()
    val submit = {
        if (!isEmpty && !isWriting) {
            focus.clearFocus()
            onSend()
        }
    }
    Column {
        EngravedRule()
        Row(
            Modifier.page().navigationBarsPadding().padding(horizontal = margin, vertical = 12.dp),
            Arrangement.spacedBy(10.dp), Alignment.Bottom,
        ) {
            val field = Modifier.weight(1f).onPreviewKeyEvent {
                val isEnter = it.key == Key.Enter || it.key == Key.NumPadEnter
                if (isEnter && it.type == KeyEventType.KeyDown) submit()
                isEnter
            }
            Box(field) {
                LargestText(1.8f) {
                    Sunken(
                        draft, "Your question", if (isLargeText) "Your question" else "Ask about your numbers", Entry.SENTENCES,
                        ImeAction.Send, limit, submit, maxLines = 4,
                    )
                }
            }
            if (isWriting) {
                Key("Stop", onStop) { Spacer(Modifier.size(14.dp).background(palette.enamel, RoundedCornerShape(2.dp))) }
            } else {
                Key("Send", submit, isEnabled = !isEmpty) { Icon(IconKind.UP, color = palette.enamel) }
            }
        }
    }
}

@Composable
private fun Key(label: String, onClick: () -> Unit, isEnabled: Boolean = true, sign: @Composable () -> Unit) {
    Box(
        Modifier.size(52.dp).background(palette.ink.copy(alpha = if (isEnabled) 1f else 0.4f), RoundedCornerShape(9.dp))
            .clickable(null, indication = null, enabled = isEnabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { sign() }
}
