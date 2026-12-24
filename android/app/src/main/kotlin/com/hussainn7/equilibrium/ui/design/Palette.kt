package com.hussainn7.equilibrium.ui.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The colours of the instrument. Yellow is always a range, blue is always you, and
 * nothing changes colour between a good day and a bad one.
 */
@Immutable
data class Palette(
    val isDark: Boolean,
    // Surface
    val enamel: Color,
    val lit: Color,
    val recess: Color,
    val recess2: Color,
    /** Engraved rule: one dp dark over one dp light. */
    val line: Color,
    val lineHighlight: Color,
    // Words and marks
    val ink: Color,
    val ink2: Color,
    /** Graphics only, too light for text. */
    val tick: Color,
    // You, measured
    val steel: Color,
    /** Graphics only. */
    val steel2: Color,
    // A range
    val spirit: Color,
    val spiritEdge: Color,
    val band: Color,
    val off: Color,
    // The vial
    val liquid: List<Pair<Float, Color>>,
    val veil: Color,
    val glass: Color,
    val glassLine: Color,
    val emptyGlass: Color,
    val rim: Color,
    val air: Color,
    val airTop: Color,
    val airMiddle: Color,
    val airBottom: Color,
    val caustic: Color,
    val mark: Color,
    val shade: Color,
    val contact: Color,
    val endShade: Color,
    val bubbleShade: Color,
    val shine: Color,
) {
    companion object {
        val Light = Palette(
            isDark = false,
            enamel = Color(0xFFDCE3DC), lit = Color(0xFFEDF1EC),
            recess = Color(0xFFC6CFC7), recess2 = Color(0xFFD3DBD4),
            line = Color(0xFFB3BFB6), lineHighlight = Color(0xFFF1F5F0),
            ink = Color(0xFF14201B), ink2 = Color(0xFF46544C), tick = Color(0xFF6F7D75),
            steel = Color(0xFF2A3D8F), steel2 = Color(0xFF6476BE),
            spirit = Color(0xFFE3DB38), spiritEdge = Color(0xFF857C05),
            band = Color(0xFFE3E2A0), off = Color(0xFFEDEDAB),
            liquid = listOf(
                0f to Color(0xFFB4AA0E), 0.09f to Color(0xFFE2DB2C), 0.46f to Color(0xFFF1EC55),
                0.88f to Color(0xFFE6DF34), 1f to Color(0xFFB2A70F),
            ),
            veil = Color(0xFFEFF4EC).copy(alpha = 0.62f),
            glass = Color.White.copy(alpha = 0.55f), glassLine = Color(0xFF7F8B80).copy(alpha = 0.55f),
            emptyGlass = Color.White.copy(alpha = 0.17f),
            rim = Color(0xFF3F3D08), air = Color(0xFFFFFFFA),
            airTop = Color(0xFFFFFFFA).copy(alpha = 0.30f), airMiddle = Color(0xFFFFFFFA).copy(alpha = 0.78f),
            airBottom = Color(0xFFFFFFFA).copy(alpha = 0.95f),
            caustic = Color(0xFFFFFFF2).copy(alpha = 0.95f), mark = Color(0xFF14201B),
            shade = Color(0xFF14201B), contact = Color(0xFF14201B).copy(alpha = 0.20f),
            endShade = Color(0xFF14201B).copy(alpha = 0.13f), bubbleShade = Color(0xFF7A7206).copy(alpha = 0.30f),
            shine = Color.White.copy(alpha = 0.95f),
        )

        val Dark = Palette(
            isDark = true,
            enamel = Color(0xFF22302C), lit = Color(0xFF2C3C37),
            recess = Color(0xFF18231F), recess2 = Color(0xFF1D2926),
            line = Color(0xFF3E4F48), lineHighlight = Color(0xFF15201C),
            ink = Color(0xFFEAF0E8), ink2 = Color(0xFFA9B8AF), tick = Color(0xFF7F9087),
            steel = Color(0xFFB3C0F7), steel2 = Color(0xFF7C8DD6),
            spirit = Color(0xFFD9D13A), spiritEdge = Color(0xFFD9D13A),
            band = Color(0xFF445B45), off = Color(0xFF314B44),
            liquid = listOf(
                0f to Color(0xFF8D850E), 0.09f to Color(0xFFCFC72A), 0.46f to Color(0xFFEBE450),
                0.88f to Color(0xFFD2CA2C), 1f to Color(0xFF857D0C),
            ),
            veil = Color(0xFF18363F).copy(alpha = 0.88f),
            glass = Color(0xFFDDE9DF).copy(alpha = 0.10f), glassLine = Color(0xFFC6D4CA).copy(alpha = 0.30f),
            emptyGlass = Color(0xFFDDE9DF).copy(alpha = 0.03f),
            rim = Color(0xFF0D1512), air = Color(0xFFFBFBE2),
            airTop = Color(0xFFFBFBE2).copy(alpha = 0.86f), airMiddle = Color(0xFFFBFBE2).copy(alpha = 0.96f),
            airBottom = Color(0xFFFBFBE2),
            caustic = Color(0xFFFFFDD0).copy(alpha = 0.55f), mark = Color(0xFF0D1512),
            shade = Color(0xFF07100C), contact = Color(0xFF07100C).copy(alpha = 0.45f),
            endShade = Color(0xFF07100C).copy(alpha = 0.30f), bubbleShade = Color(0xFF2E2B02).copy(alpha = 0.55f),
            shine = Color.White.copy(alpha = 0.62f),
        )
    }
}

private val LocalPalette = staticCompositionLocalOf { Palette.Light }

/** The colours in use, light or dark. */
val palette: Palette
    @Composable @ReadOnlyComposable get() = LocalPalette.current

@Composable
fun EquilibriumTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (dark) Palette.Dark else Palette.Light
    CompositionLocalProvider(
        LocalPalette provides colors,
        LocalTextSelectionColors provides TextSelectionColors(colors.steel, colors.steel.copy(alpha = 0.28f)),
        content = content,
    )
}
