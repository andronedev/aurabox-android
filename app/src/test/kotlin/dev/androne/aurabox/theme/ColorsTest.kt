package dev.androne.aurabox.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.androne.aurabox.protocol.LedColor
import kotlin.test.Test
import kotlin.test.assertTrue

class ColorsTest {
    @Test
    fun `everything can be read, whatever the light of the box`() {
        for (accent in LedColor.entries - LedColor.BLACK) {
            for (isDark in listOf(true, false)) {
                with(colorScheme(accent, isDark)) {
                    val pairs =
                        listOf(
                            Triple(onSurface, surface, 7f),
                            Triple(onSurfaceVariant, surface, 4.5f),
                            Triple(onPrimaryContainer, primaryContainer, 4.3f),
                            Triple(onSecondaryContainer, secondaryContainer, 4.5f),
                            Triple(onPrimary, primary, 4.5f),
                            Triple(primary, surface, 4.5f),
                            Triple(error, surface, 4.5f),
                        )
                    for ((front, back, least) in pairs) {
                        val contrast = contrast(front, back)
                        assertTrue(contrast >= least, "$accent dark=$isDark: $contrast for $front on $back")
                    }
                }
            }
        }
    }

    private fun contrast(
        one: Color,
        other: Color,
    ): Float {
        val (dark, light) = listOf(one.luminance(), other.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
