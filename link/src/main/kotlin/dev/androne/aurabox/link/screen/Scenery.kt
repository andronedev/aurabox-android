package dev.androne.aurabox.link.screen

import dev.androne.aurabox.protocol.BoxState
import dev.androne.aurabox.protocol.LedColor
import java.time.LocalTime

/** What the views need to be drawn. */
data class Scenery(
    /** Null while the clock is not set. */
    val time: LocalTime? = null,
    val has12Hours: Boolean = false,
    val celsius: Int? = null,
    val isFahrenheit: Boolean = false,
    /** Null when the box does not tell it. */
    val lamp: LedColor? = LedColor.WHITE,
    val music: Music? = null,
)

/**
 * What the box draws from, as far as its state tells. It never tells what it hears: the music is made up.
 *
 * @param now any clock in milliseconds.
 */
fun BoxState.scenery(
    time: LocalTime,
    now: Long,
    isFahrenheit: Boolean = false,
) = Scenery(
    time = time,
    has12Hours = settings?.has12Hours == true,
    celsius = celsius,
    isFahrenheit = isFahrenheit,
    lamp = settings?.lamp,
    music = if (isPlaying) Music.demo(now) else null,
)

/** What the box hears at one moment. */
data class Music(
    /** How loud each column is, from 0 to 10, the bass on the left. */
    val levels: List<Int>,
    /** How many beats there were, up to a day of them. */
    val beats: Int,
    /** Milliseconds since the last one. */
    val sinceBeat: Int,
    /** How far the song is. */
    val seconds: Int,
    /** How long it lasts. */
    val length: Int,
) {
    companion object {
        private const val BEAT = 500
        private const val BEATS = 172_800
        private const val LENGTH = 215
        private const val STEP = 120

        /** A made up song, [now] milliseconds after its start. */
        fun demo(now: Long): Music {
            val sinceBeat = (now % BEAT).toInt()
            val kick = 5 - sinceBeat * 5 / BEAT
            return Music(
                levels =
                    List(10) { column ->
                        val swing = noise(column, (now / STEP % BEATS).toInt()) % 5
                        (2 + swing + if (column < 4) kick else 0).coerceAtMost(10)
                    },
                beats = (now / BEAT % BEATS).toInt(),
                sinceBeat = sinceBeat,
                seconds = (now / 1_000 % LENGTH).toInt(),
                length = LENGTH,
            )
        }
    }
}

/** The same number for the same place and moment, without a pattern to see. */
internal fun noise(
    a: Int,
    b: Int,
): Int {
    val mixed = (a * -0x61C8864F xor b * -0x7A143589) * -0x3D4D51C3
    return (mixed xor (mixed ushr 15)) and Int.MAX_VALUE
}
