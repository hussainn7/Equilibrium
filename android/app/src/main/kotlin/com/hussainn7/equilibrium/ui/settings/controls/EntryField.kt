package com.hussainn7.equilibrium.ui.settings.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.isLargeText
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.shell.pasted

/** What is typed into a field, which decides the keyboard and how much there is to see. */
enum class Entry {
    /** A few words on one line. */
    LINE,

    /** Whole sentences. The field grows with them. */
    SENTENCES,

    /** Something the keyboard must not correct. */
    ADDRESS,

    /** Shows dots instead of the text. */
    SECRET,
}

/**
 * Something to fill in, sunk into the surface like the segmented control.
 *
 * @param onPaste offers the clipboard as long as the field is empty, and is told once the
 *   text is in.
 */
@Composable
fun EntryField(
    label: String,
    example: String,
    state: TextFieldState,
    modifier: Modifier = Modifier,
    entry: Entry = Entry.LINE,
    action: ImeAction = ImeAction.Done,
    limit: InputTransformation? = null,
    onPaste: (() -> Unit)? = null,
    onSubmit: () -> Unit = {},
) {
    val context = LocalContext.current
    Column(modifier.fillMaxWidth().aboveKeyboard(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Role.LABEL, Modifier.clearAndSetSemantics {}, color = palette.ink2)
        val offersPaste = onPaste != null && state.text.isEmpty()
        Sunken(state, label, example, entry, action, limit, onSubmit, isTall = offersPaste && isLargeText) {
            if (offersPaste) {
                QuietButton(
                    "Paste",
                    {
                        context.pasted()?.let {
                            state.setTextAndPlaceCursorAtEnd(it)
                            onPaste()
                        }
                    },
                )
            } else if (state.text.isNotEmpty()) {
                Box(
                    Modifier.size(48.dp).clickable(null, indication = null, role = SemanticsRole.Button) { state.clearText() }
                        .semantics { contentDescription = "Clear" },
                    contentAlignment = Alignment.CenterEnd,
                ) { Icon(IconKind.CLOSE, color = palette.ink2, scale = 0.75f) }
            }
        }
    }
}

/**
 * The field itself, with something at its end.
 *
 * @param isTall puts the end below the text, because very large letters need the whole width.
 */
@Composable
fun Sunken(
    state: TextFieldState,
    label: String,
    example: String,
    entry: Entry,
    action: ImeAction,
    limit: InputTransformation?,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    isTall: Boolean = false,
    maxLines: Int = 6,
    end: @Composable () -> Unit = {},
) {
    val colors = palette
    val source = remember { MutableInteractionSource() }
    val isFocused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(9.dp)
    val style = Role.ROW.style().copy(color = colors.ink)
    val field = Modifier.fillMaxWidth().semantics { contentDescription = label }
    val decorated = @Composable { inner: @Composable () -> Unit ->
        val text = @Composable { place: Modifier ->
            Box(place.padding(vertical = 14.dp)) {
                if (state.text.isEmpty()) Text(example, Role.ROW, Modifier.clearAndSetSemantics {}, color = colors.ink2)
                inner()
            }
        }
        val box = Modifier.fillMaxWidth().background(colors.recess2, shape)
            .border(if (isFocused) 1.6.dp else 1.dp, if (isFocused) colors.ink else colors.line, shape)
            .defaultMinSize(minHeight = 52.dp).padding(horizontal = 14.dp)
        if (isTall) {
            Column(box) {
                text(Modifier)
                end()
            }
        } else {
            Row(box, Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                text(Modifier.weight(1f))
                end()
            }
        }
    }
    Box(modifier) {
        if (entry == Entry.SECRET) {
            BasicSecureTextField(
                state, field,
                textStyle = style, cursorBrush = SolidColor(colors.ink), interactionSource = source,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = action),
                onKeyboardAction = { onSubmit() }, decorator = { decorated(it) },
            )
        } else {
            BasicTextField(
                state, field,
                inputTransformation = limit, textStyle = style, cursorBrush = SolidColor(colors.ink), interactionSource = source,
                keyboardOptions = if (entry == Entry.ADDRESS) {
                    KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, KeyboardType.Uri, action)
                } else {
                    KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = action)
                },
                onKeyboardAction = { onSubmit() },
                lineLimits = if (entry == Entry.SENTENCES) TextFieldLineLimits.MultiLine(1, maxLines) else TextFieldLineLimits.SingleLine,
                decorator = { decorated(it) },
            )
        }
    }
}

/** Keeps a text to [longest] characters and on one paragraph, whatever is pasted into it. */
fun oneParagraph(longest: Int) = InputTransformation {
    if (asCharSequence().any { it == '\n' }) replace(0, length, asCharSequence().toString().replace(Regex("\\s*\\n\\s*"), " "))
    if (length > longest) replace(longest, length, "")
}
