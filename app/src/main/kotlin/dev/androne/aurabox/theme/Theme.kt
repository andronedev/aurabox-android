package dev.androne.aurabox.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.androne.aurabox.protocol.LedColor

/** Two families only: the rounded square of a LED, and the pill of what waits to be touched. */
private val AuraboxShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(22.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

/** @param accent the colour of what the box shows, which the whole application takes. */
@Composable
fun AuraboxTheme(
    accent: LedColor = LedColor.WHITE,
    isDark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = remember(accent, isDark) { colorScheme(accent, isDark) }
    MaterialExpressiveTheme(
        colorScheme = colors,
        motionScheme = MotionScheme.expressive(),
        shapes = AuraboxShapes,
        typography = AuraboxTypography,
    ) {
        MaterialTheme(colorScheme = colors.withMovingAccent(), content = content)
    }
}

@Composable
private fun ColorScheme.withMovingAccent(): ColorScheme =
    copy(
        primary = moving(primary),
        onPrimary = moving(onPrimary),
        primaryContainer = moving(primaryContainer),
        onPrimaryContainer = moving(onPrimaryContainer),
        secondaryContainer = moving(secondaryContainer),
        onSecondaryContainer = moving(onSecondaryContainer),
    )

@Composable
private fun moving(color: Color): Color {
    val moving by animateColorAsState(color, MaterialTheme.motionScheme.slowEffectsSpec(), label = "accent")
    return moving
}
