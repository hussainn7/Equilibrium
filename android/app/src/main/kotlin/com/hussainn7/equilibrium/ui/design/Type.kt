package com.hussainn7.equilibrium.ui.design

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.hussainn7.equilibrium.R
import java.util.Locale
import kotlin.math.roundToInt

/** National Park, drawn from the routed signs of US parks. One family for everything. */
@OptIn(ExperimentalTextApi::class)
val NationalPark = FontFamily(
    listOf(400, 500, 550, 600, 650).map { weight ->
        Font(
            R.font.national_park, FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
        )
    },
)

/** The type scale. Every style grows with the text size chosen on the phone. */
enum class Role(val size: Int, private val line: Int, val weight: Int, private val tracking: Double = 0.0) {
    /** The one big value on a detail screen. */
    DISPLAY(64, 68, 500, -1.6),

    /** The verdict on Today. */
    VERDICT(42, 46, 500, -0.6),

    /** The verdict on a detail screen. */
    TITLE(34, 39, 500, -0.6),

    /** Recovery, Sleep and Load on Today. */
    VALUE(32, 38, 500, -0.4),

    /** Section titles. */
    SECTION(21, 26, 600, -0.1),

    /** The reason under a verdict, running text. */
    REASON(18, 26, 400),

    /** Rows and buttons. */
    ROW(17, 23, 500),

    /** Labels and comparisons. */
    LABEL(15, 20, 500),

    /** Axes, keys and tabs. Nothing is smaller. */
    AXIS(13, 18, 500),
    ;

    fun style(weight: Int = this.weight): TextStyle = TextStyle(
        fontFamily = NationalPark,
        fontWeight = FontWeight(weight),
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = tracking.sp,
        // Figures of equal width, so numbers never jump.
        fontFeatureSettings = "tnum",
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        // A headline breaks into lines of similar length.
        lineBreak = if (this == VERDICT || this == TITLE || this == VALUE) LineBreak.Heading else LineBreak.Unspecified,
    )
}

/** For drawings, where the size is part of the geometry. */
fun fixedStyle(size: TextUnit, weight: Int = 500, color: Color): TextStyle = TextStyle(
    fontFamily = NationalPark, fontWeight = FontWeight(weight), fontSize = size, color = color, fontFeatureSettings = "tnum",
)

@Composable
fun Text(
    text: String,
    role: Role,
    modifier: Modifier = Modifier,
    color: Color = palette.ink,
    weight: Int = role.weight,
    align: TextAlign = TextAlign.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
) = Text(AnnotatedString(if (role == Role.REASON) text.keepingLastWords else text), role, modifier, color, weight, align, maxLines)

/** The last line of a sentence is never one short word. The end stays short enough for the largest text. */
internal val String.keepingLastWords: String
    get() {
        if (count { it == ' ' } < 4) return this
        val words = split(' ')
        var end = words.last()
        for (word in words.dropLast(1).asReversed()) {
            if (end.length >= 11 || word.length + end.length > 15) break
            end = "$word\u00A0$end"
        }
        return dropLast(end.length) + end
    }

@Composable
fun Text(
    text: AnnotatedString,
    role: Role,
    modifier: Modifier = Modifier,
    color: Color = palette.ink,
    weight: Int = role.weight,
    align: TextAlign = TextAlign.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(
        text, modifier, style = role.style(weight).copy(color = color, textAlign = align),
        maxLines = maxLines, overflow = TextOverflow.Ellipsis,
    )
}

/** "7 h 40", with a small h. */
@Composable
fun DurationText(minutes: Double, role: Role, modifier: Modifier = Modifier, color: Color = palette.ink, weight: Int = role.weight) {
    val total = minutes.roundToInt()
    Text(
        duration(minutes, if (role == Role.DISPLAY) 0.42 else 0.56), role, color = color, weight = weight, maxLines = 1,
        modifier = modifier.semantics {
            contentDescription = if (total < 60) "$total minutes" else "${total / 60} hours ${total % 60} minutes"
        },
    )
}

fun duration(minutes: Double, unitScale: Double): AnnotatedString = buildAnnotatedString {
    val total = minutes.roundToInt()
    val unit = SpanStyle(fontSize = unitScale.em)
    if (total < 60) {
        append("$total")
        withStyle(unit) { append(" min") }
    } else {
        append("${total / 60}")
        withStyle(unit) { append(" h") }
        append(String.format(Locale.ROOT, " %02d", total % 60))
    }
}
