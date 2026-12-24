package com.hussainn7.equilibrium.ui.charts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.ThatFits
import com.hussainn7.equilibrium.ui.design.keepingLastWords
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette

/** Running text under a title. */
@Composable
fun Prose(text: String, modifier: Modifier = Modifier) =
    Text(text.keepingLastWords, Role.ROW, modifier, color = palette.ink2, weight = 400)

/**
 * The top of a detail screen: the verdict, one value with its usual, and why.
 *
 * @param usual a few [Compared], below each other.
 */
@Composable
fun DetailHead(
    verdict: String,
    reason: String?,
    modifier: Modifier = Modifier,
    value: (@Composable () -> Unit)? = null,
    usual: @Composable ColumnScope.() -> Unit = {},
) {
    Column(modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(start = margin, end = margin, top = 16.dp, bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(verdict, Role.TITLE, Modifier.semantics { heading() })
            if (value != null) {
                ThatFits(
                    {
                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            Column(Modifier.alignBy(LastBaseline)) { value() }
                            Column(Modifier.alignBy(LastBaseline), content = usual)
                        }
                    },
                    {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            value()
                            Column(content = usual)
                        }
                    },
                )
            }
            if (reason != null) Text(reason, Role.REASON)
        }
        EngravedRule()
    }
}

/** "usual 61", with the number in ink. */
@Composable
fun Compared(word: String, value: String, modifier: Modifier = Modifier) {
    val colors = palette
    Text(
        buildAnnotatedString {
            append("$word ")
            withStyle(SpanStyle(colors.ink, fontWeight = FontWeight(600))) { append(value) }
        },
        Role.LABEL, modifier, color = colors.ink2,
    )
}
