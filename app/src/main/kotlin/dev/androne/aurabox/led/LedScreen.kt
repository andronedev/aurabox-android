package dev.androne.aurabox.led

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Picture
import dev.androne.aurabox.theme.AuraboxTheme
import dev.androne.aurabox.theme.BoxColors
import dev.androne.aurabox.theme.light
import kotlin.math.roundToInt

/** The front of the box is this many dots wide: the screen and a border of one dot. */
internal const val FRONT = Picture.SIZE + 2

/** Between the LEDs, on the front. */
private val near = Lights(margin = 1, blur = 0.7f, strength = 0.38f)

/** On what is around the box. */
private val far = Lights(margin = 9, blur = 2.3f, strength = 0.8f)

/**
 * The screen of the box, alone and alive. A new [picture] only draws again: nothing is composed.
 *
 * @param isShining whether its light spills over what is around, past the bounds of this composable.
 */
@Composable
fun LedScreen(
    picture: () -> Picture,
    modifier: Modifier = Modifier,
    isShining: Boolean = true,
) {
    val latest by rememberUpdatedState(picture)
    val shown by remember { derivedStateOf { latest() } }
    val between by remember { derivedStateOf { near.of(shown) } }
    val around by remember { derivedStateOf { far.of(shown) } }
    Spacer(
        modifier.aspectRatio(1f).drawBehind {
            val dot = size.width / FRONT
            if (isShining) drawLights(around, far, dot)
            drawRoundRect(BoxColors.case, cornerRadius = CornerRadius(dot))
            drawLeds(shown, dot) { it == LedColor.BLACK }
            drawLights(between, near, dot)
            drawLeds(shown, dot) { it != LedColor.BLACK }
            drawRoundRect(BoxColors.edge, cornerRadius = CornerRadius(dot), style = Stroke(dot / 14))
        },
    )
}

private inline fun DrawScope.drawLeds(
    picture: Picture,
    dot: Float,
    isDrawn: (LedColor) -> Boolean,
) {
    val led = Size(dot * 0.8f, dot * 0.8f)
    for (y in 0 until Picture.SIZE) {
        for (x in 0 until Picture.SIZE) {
            val color = picture[x, y]
            if (isDrawn(color)) {
                drawRoundRect(color.light, Offset((x + 1.1f) * dot, (y + 1.1f) * dot), led, CornerRadius(dot * 0.2f))
            }
        }
    }
}

private fun DrawScope.drawLights(
    image: ImageBitmap,
    lights: Lights,
    dot: Float,
) {
    val start = ((1 - lights.margin) * dot).roundToInt()
    val side = ((Picture.SIZE + 2 * lights.margin) * dot).roundToInt()
    drawImage(
        image = image,
        dstOffset = IntOffset(start, start),
        dstSize = IntSize(side, side),
        filterQuality = FilterQuality.Low,
    )
}

@PreviewLightDark
@Composable
private fun LedScreenPreview() {
    AuraboxTheme {
        Surface {
            Row(Modifier.padding(32.dp), Arrangement.spacedBy(32.dp)) {
                LedScreen({ Picture { x, y -> LedColor.entries[(x + y) % 8] } }, Modifier.size(160.dp))
                LedScreen({ Picture.BLACK }, Modifier.size(72.dp), isShining = false)
            }
        }
    }
}
