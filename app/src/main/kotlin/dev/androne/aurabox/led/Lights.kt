package dev.androne.aurabox.led

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Picture
import dev.androne.aurabox.theme.light
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * The light a [Picture] throws around: a small blurred image to stretch over the LEDs.
 *
 * @param margin how many dots it goes past the picture on each side.
 * @param blur in dots, one standard deviation.
 * @param strength from 0 to 1, the most it hides what is behind.
 */
internal class Lights(
    val margin: Int,
    blur: Float,
    private val strength: Float,
) {
    private val side = (Picture.SIZE + 2 * margin) * PIXELS

    /** How much each dot of a row gives to each pixel of a row. */
    private val shares =
        Array(side) { pixel ->
            FloatArray(Picture.SIZE) { dot ->
                val far = (pixel + 0.5f) / PIXELS - margin - dot - 0.5f
                exp(-far * far / (2 * blur * blur)) / (blur * ROOT_OF_TWO_PI)
            }
        }

    fun of(picture: Picture): ImageBitmap {
        val red = blurred(picture) { it.red }
        val green = blurred(picture) { it.green }
        val blue = blurred(picture) { it.blue }
        val pixels =
            IntArray(side * side) {
                val most = maxOf(red[it], green[it], blue[it])
                if (most <= 0f) return@IntArray 0

                fun part(value: Float) = (value / most * 255).roundToInt()
                val alpha = (most * strength * 255).roundToInt().coerceAtMost(255)
                (alpha shl 24) or (part(red[it]) shl 16) or (part(green[it]) shl 8) or part(blue[it])
            }
        return Bitmap.createBitmap(pixels, side, side, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private inline fun blurred(
        picture: Picture,
        part: (Color) -> Float,
    ): FloatArray {
        val parts = FloatArray(LedColor.entries.size) { if (it == 0) 0f else part(LedColor.entries[it].light) }
        val rows = FloatArray(side * Picture.SIZE)
        for (y in 0 until Picture.SIZE) {
            for (x in 0 until Picture.SIZE) {
                val light = parts[picture[x, y].ordinal]
                if (light > 0f) {
                    for (pixel in 0 until side) rows[y * side + pixel] += light * shares[pixel][x]
                }
            }
        }
        return FloatArray(side * side) { at ->
            var sum = 0f
            for (y in 0 until Picture.SIZE) sum += rows[y * side + at % side] * shares[at / side][y]
            sum
        }
    }

    private companion object {
        const val PIXELS = 2
        const val ROOT_OF_TWO_PI = 2.5066f
    }
}
