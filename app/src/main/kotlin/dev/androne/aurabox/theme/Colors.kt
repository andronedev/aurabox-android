package dev.androne.aurabox.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.lerp
import dev.androne.aurabox.protocol.LedColor

/** What a LED looks like, off included. */
val LedColor.light: Color
    get() =
        when (this) {
            LedColor.BLACK -> Color(0xFF1B1C21)
            LedColor.RED -> Color(0xFFFF4338)
            LedColor.GREEN -> Color(0xFF2FE06A)
            LedColor.YELLOW -> Color(0xFFFFC928)
            LedColor.BLUE -> Color(0xFF3F6BFF)
            LedColor.MAGENTA -> Color(0xFFFF4FD0)
            LedColor.CYAN -> Color(0xFF35DCF2)
            LedColor.WHITE -> Color(0xFFFBFBFF)
        }

/** The front of the box, the same in the light and in the dark. */
internal object BoxColors {
    val case = Color(0xFF060709)
    val edge = Color(0xFF2B2D35)
}

private val INK = Color(0xFF14161B)
private val CHALK = Color(0xFFF4F5F7)

/** One colour at a time, that of the light of the box, over greys that never change. White stands for no colour. */
internal fun colorScheme(
    accent: LedColor,
    isDark: Boolean,
): ColorScheme = if (isDark) darkColors(accent) else lightColors(accent)

private fun darkColors(accent: LedColor): ColorScheme {
    val light = accent.light
    val hasColor = accent != LedColor.WHITE
    val container = Color(0xFF24272E)
    return darkColorScheme(
        primary = if (hasColor) light.toned(0.82f, 0.75f) else CHALK,
        onPrimary = if (hasColor) light.toned(0.2f, 0.3f) else INK,
        primaryContainer = light,
        onPrimaryContainer = accent.ink,
        secondaryContainer = if (hasColor) lerp(container, light, 0.11f) else container,
        onSecondaryContainer = if (hasColor) light.toned(0.92f, 0.25f) else CHALK,
        background = Color(0xFF0E0F13),
        onBackground = CHALK,
        surface = Color(0xFF0E0F13),
        onSurface = CHALK,
        onSurfaceVariant = Color(0xFFA3A9B4),
        surfaceContainerLow = Color(0xFF15171C),
        surfaceContainer = Color(0xFF1B1D23),
        surfaceContainerHigh = container,
        surfaceContainerHighest = Color(0xFF2C2F37),
        outline = Color(0xFF757B87),
        outlineVariant = Color(0xFF3A3E47),
        error = Color(0xFFFF8A80),
        onError = Color(0xFF3B0500),
    )
}

private fun lightColors(accent: LedColor): ColorScheme {
    val light = accent.light
    val hasColor = accent != LedColor.WHITE
    val container = Color(0xFFE0E3E9)
    return lightColorScheme(
        primary = if (hasColor) light.toned(0.46f, 0.7f) else INK,
        onPrimary = Color.White,
        primaryContainer = if (hasColor) light else INK,
        onPrimaryContainer = if (hasColor) accent.ink else CHALK,
        secondaryContainer = if (hasColor) lerp(container, light, 0.15f) else container,
        onSecondaryContainer = if (hasColor) light.toned(0.28f, 0.4f) else INK,
        background = Color(0xFFF1F2F5),
        onBackground = INK,
        surface = Color(0xFFF1F2F5),
        onSurface = INK,
        onSurfaceVariant = Color(0xFF565C68),
        surfaceContainerLow = Color(0xFFEBEDF1),
        surfaceContainer = Color(0xFFE6E8ED),
        surfaceContainerHigh = container,
        surfaceContainerHighest = Color(0xFFD8DBE2),
        outline = Color(0xFF757B87),
        outlineVariant = Color(0xFFC3C7D0),
        error = Color(0xFFB3261E),
        onError = Color.White,
    )
}

/** What is written over the light of a LED. Blue is the only dark one. */
private val LedColor.ink: Color
    get() =
        when (this) {
            LedColor.BLUE -> Color.White
            LedColor.WHITE -> INK
            else -> light.toned(0.16f, 0.25f)
        }

/** The same hue with another lightness, from 0 to 1, and a share of its colour. */
private fun Color.toned(
    lightness: Float,
    chroma: Float,
): Color {
    val lab = convert(ColorSpaces.Oklab)
    return Color(lightness, lab.component2() * chroma, lab.component3() * chroma, 1f, ColorSpaces.Oklab)
        .convert(ColorSpaces.Srgb)
}
