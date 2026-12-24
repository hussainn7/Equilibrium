package com.hussainn7.equilibrium.ui.settings.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.keepingLastWords
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette

/** Divides rows inside a section. Sections themselves end with an [EngravedRule]. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Spacer(modifier.padding(horizontal = margin).fillMaxWidth().height(1.dp).background(palette.line))
}

/** Rows under one title. Unlike in a `Part` they run from edge to edge, so a press shows across the full width. */
@Composable
fun RowSection(title: String? = null, note: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        if (title != null || note != null) {
            Column(
                Modifier.padding(start = margin, end = margin, top = 22.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (title != null) Text(title, Role.SECTION, Modifier.semantics { heading() })
                if (note != null) SmallPrint(note)
            }
        }
        content()
        EngravedRule()
    }
}

/**
 * The start of a screen: what is the case, then why.
 *
 * @param isNews the screen changed by itself, so TalkBack says it.
 */
@Composable
fun Opening(title: String, text: String, isNews: Boolean = false, extra: @Composable ColumnScope.() -> Unit = {}) {
    Column(
        Modifier.fillMaxWidth().padding(start = margin, end = margin, top = 18.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            title, Role.TITLE,
            Modifier.semantics {
                heading()
                if (isNews) liveRegion = LiveRegionMode.Polite
            },
        )
        Text(text, Role.REASON)
        extra()
    }
}

/** Something to do in another app. The words between ** are the ones to look for on its screen. */
@Composable
fun Directions(text: String, role: Role = Role.REASON) {
    val words = remember(text) {
        buildAnnotatedString {
            text.keepingLastWords.split("**").forEachIndexed { i, part ->
                if (i % 2 == 0) append(part) else withStyle(SpanStyle(fontWeight = FontWeight(650))) { append(part) }
            }
        }
    }
    Text(words, role)
}

/** Short statements, each with a mark, such as what is sent and what never is. */
@Composable
fun Statements(vararg items: String) {
    val scale = LocalDensity.current.fontScale
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (text in items) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // As high as the first line, so that the mark stays in its middle.
                Box(Modifier.height((Role.ROW.size * 1.35f * scale).dp), contentAlignment = Alignment.Center) {
                    Spacer(Modifier.size((9 * scale).dp, (1.8f * scale).dp).background(palette.ink))
                }
                Text(text.keepingLastWords, Role.ROW)
            }
        }
    }
}

/** What else there is to know, in small print. */
@Composable
fun SmallPrint(text: String, modifier: Modifier = Modifier) = Text(text.keepingLastWords, Role.LABEL, modifier, color = palette.ink2)

/** Text as it is, sunk into the surface like something to read off. */
@Composable
fun Exact(text: String, modifier: Modifier = Modifier) {
    SelectionContainer(modifier.padding(horizontal = margin).fillMaxWidth()) {
        Text(text, Role.LABEL, Modifier.fillMaxWidth().background(palette.recess2, RoundedCornerShape(9.dp)).padding(16.dp))
    }
}
