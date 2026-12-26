package dev.androne.aurabox.link.screen

import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.LedColor.BLACK
import dev.androne.aurabox.protocol.LedColor.BLUE
import dev.androne.aurabox.protocol.LedColor.CYAN
import dev.androne.aurabox.protocol.LedColor.GREEN
import dev.androne.aurabox.protocol.LedColor.MAGENTA
import dev.androne.aurabox.protocol.LedColor.RED
import dev.androne.aurabox.protocol.LedColor.WHITE
import dev.androne.aurabox.protocol.LedColor.YELLOW
import dev.androne.aurabox.protocol.Picture
import dev.androne.aurabox.protocol.View
import java.time.LocalTime
import kotlin.math.abs

private const val SIZE = Picture.SIZE

/** Steps after which a motion starts again, so that any clock fits. */
private const val LONG_TIME = 1L shl 30

private val RAINBOW = listOf(RED, YELLOW, GREEN, CYAN, BLUE, MAGENTA)

/** What the box draws for [view], [now] being any clock in milliseconds. Follows the firmware's scenes. */
fun draw(
    view: View,
    scenery: Scenery,
    now: Long,
): Picture =
    when (view) {
        View.CLOCK -> clock(scenery.time, scenery.has12Hours)
        View.TEMPERATURE -> temperature(scenery.celsius, scenery.isFahrenheit)
        View.LAMP -> scenery.lamp?.let { color -> Picture { _, _ -> color } } ?: UNKNOWN_PICTURE
        View.MUSIC -> music(scenery.music)
        View.FOREST -> forest(now)
        View.PARTY -> party(scenery.music, now)
        View.RAINBOW -> Picture { x, y -> RAINBOW[((x + y + now / 120) / 2 % 6).toInt()] }
        View.COUNTDOWN -> clock(LocalTime.MIDNIGHT, has12Hours = false)
        View.PULSE -> pulse(scenery.music, now)
        View.FIRE -> fire(scenery.music, (now / 90 % LONG_TIME).toInt())
        View.RAIN -> rain(now)
        View.SONG -> song(scenery.music)
    }

/** The sign of Bluetooth that the box shows while it waits for a phone, with a line of [light] going down it. */
fun bluetooth(
    color: LedColor,
    light: LedColor = color,
    now: Long = 0,
): Picture =
    Picture { x, y ->
        when {
            BLUETOOTH[y][x] != '#' -> BLACK
            (now / 90 % 16).toInt() == y -> light
            else -> color
        }
    }

/** Hours above minutes, and a drop that falls between the digits in a minute. */
private fun clock(
    time: LocalTime?,
    has12Hours: Boolean,
): Picture {
    if (time == null) return UNKNOWN_PICTURE
    val hour = if (has12Hours) (time.hour + 11) % 12 + 1 else time.hour
    val numbers = numbers(hour, time.minute, WHITE, CYAN, hasZero = !has12Hours)
    return Picture { x, y -> if (x in 4..5 && y == time.second / 6) BLUE else numbers(x, y) }
}

/** From cold to hot. */
fun temperatureColor(celsius: Int): LedColor =
    when {
        celsius < 18 -> BLUE
        celsius < 25 -> GREEN
        celsius < 30 -> YELLOW
        else -> RED
    }

private fun temperature(
    celsius: Int?,
    isFahrenheit: Boolean,
): Picture {
    if (celsius == null) return UNKNOWN_PICTURE
    val color = temperatureColor(celsius)
    val degrees = if (isFahrenheit) celsius * 9 / 5 + 32 else celsius
    val value = abs(degrees).coerceAtMost(199)
    return Picture { x, y ->
        when {
            x == 9 && y == 2 -> WHITE
            value >= 100 && x == 0 && y in 3..7 -> WHITE
            degrees < 0 && x == 0 && y == 5 -> color
            value >= 10 && hasDot(value / 10 % 10, x - 1, y - 3) -> color
            hasDot(value % 10, x - 5, y - 3) -> color
            else -> BLACK
        }
    }
}

private fun music(music: Music?) =
    Picture { x, y ->
        val height = SIZE - y
        when {
            height > (music?.levels?.get(x) ?: 0) -> BLACK
            height >= 9 -> RED
            height >= 6 -> YELLOW
            else -> GREEN
        }
    }

/** A diamond that swells with the bass, and a ring that leaves it on each beat. */
private fun pulse(
    music: Music?,
    now: Long,
): Picture {
    val turn = music?.let { it.beats / 4 } ?: (now / 4_000 % 6).toInt()
    val radius = (music?.levels?.subList(1, 4)?.sum() ?: 0) / 3 * 2 / 3
    val ring = music?.let { radius + 1 + it.sinceBeat / 45 }
    return Picture { x, y ->
        when (val far = fromMiddle(x) + fromMiddle(y)) {
            in 0 until radius -> RAINBOW[(turn + 3) % 6]
            radius -> RAINBOW[(turn + 4) % 6]
            ring -> WHITE
            else -> BLACK
        }
    }
}

/** Minutes above seconds and a column that fills, or a note when there is nothing to tell. */
private fun song(music: Music?): Picture {
    if (music == null) return NOTE.colored(MAGENTA)
    val numbers = numbers(music.seconds / 60, music.seconds % 60, YELLOW, MAGENTA, hasZero = false)
    val done = music.seconds * 2 * SIZE / music.length
    return Picture { x, y ->
        when {
            x !in 4..5 -> numbers(x, y)
            (SIZE - 1 - y) * 2 + x - 4 < done -> GREEN
            else -> BLUE
        }
    }
}

private fun fire(
    music: Music?,
    step: Int,
): Picture {
    val blast = music?.let { (if (it.sinceBeat < 90) 1 else 0) + (if (it.sinceBeat < 180) 1 else 0) } ?: 0
    return Picture { x, y ->
        val height = SIZE - 1 - y

        fun random(i: Int) = noise(x, i) % 5 + (4 - fromMiddle(x)) * 3 / 4
        val phase = step + noise(x, 7) % 4
        val quiet = (random(phase / 4) * (4 - phase % 4) + random(phase / 4 + 1) * (phase % 4)) / 4 + 1
        val tongue = if (music == null) quiet else (quiet + music.levels[2 * fromMiddle(x) + x % 2]) / 2 + blast
        when {
            height + 4 < tongue -> WHITE
            height + 2 < tongue -> YELLOW
            height < tongue -> RED
            noise(x, step + height) % 61 == 0 -> YELLOW
            else -> BLACK
        }
    }
}

/** Drops that fall each at their pace, their tail behind them. One fall in three is empty. */
private fun rain(now: Long) =
    Picture { x, y ->
        val fallen = ((now / (70 + noise(x, 1) % 90) + noise(x, 2) % 97) % LONG_TIME).toInt()
        when {
            noise(x, fallen / 16) % 3 == 0 -> BLACK
            fallen % 16 - y == 0 -> WHITE
            fallen % 16 - y == 1 -> CYAN
            fallen % 16 - y in 2..4 -> BLUE
            else -> BLACK
        }
    }

private val FIREFLY = listOf(5 to 1, 6 to 0, 7 to 1, 8 to 2, 9 to 1, 8 to 0, 6 to 1, 5 to 2)

private fun forest(now: Long): Picture {
    val step = (now / 400 % 40).toInt()
    val trees =
        FOREST
            .colored(GREEN)
            .with(2, 7, YELLOW)
            .with(2, 8, YELLOW)
            .with(7, 8, YELLOW)
    val (x, y) = FIREFLY[step % FIREFLY.size]
    return if (step % 5 == 0) trees else trees.with(x, y, WHITE)
}

/** Rings growing from the middle, two for each beat. */
private fun party(
    music: Music?,
    now: Long,
): Picture {
    val step = music?.let { it.beats * 2 + if (it.sinceBeat >= 200) 1 else 0 } ?: (now / 160 % 6).toInt()
    return Picture { x, y -> RAINBOW[(step - maxOf(fromMiddle(x), fromMiddle(y))).mod(6)] }
}

/** From 0 for the two dots in the middle to 4 for the edges. */
private fun fromMiddle(place: Int) = abs(2 * place - 9) / 2

/** Two numbers of two digits, one above the other. */
private fun numbers(
    top: Int,
    bottom: Int,
    topColor: LedColor,
    bottomColor: LedColor,
    hasZero: Boolean,
): (Int, Int) -> LedColor =
    { x, y ->
        val isTop = y < 5
        val value = if (isTop) top else bottom
        val hasTens = value >= 10 || hasZero || !isTop
        val isLit = (hasTens && hasDot(value / 10, x - 1, y % 5)) || hasDot(value % 10, x - 6, y % 5)
        if (!isLit) {
            BLACK
        } else if (isTop) {
            topColor
        } else {
            bottomColor
        }
    }

/** Three dots by five for each digit: fifteen bits, row by row. */
private val DIGITS = listOf(0x7B6F, 0x2C97, 0x73E7, 0x73CF, 0x5BC9, 0x79CF, 0x79EF, 0x7249, 0x7BEF, 0x7BCF)

private fun hasDot(
    digit: Int,
    x: Int,
    y: Int,
) = x in 0..2 && y in 0..4 && DIGITS[digit] shr (14 - 3 * y - x) and 1 == 1

private fun List<String>.colored(color: LedColor) = Picture { x, y -> if (this[y][x] == '#') color else BLACK }

private val DASHES = List(SIZE) { if (it == 2 || it == 7) "...####..." else ".........." }

/** Stands for a picture the box shows and never tells. */
val UNKNOWN_PICTURE = DASHES.colored(CYAN)

private val NOTE =
    listOf(
        "..........",
        "..........",
        "...#####..",
        "...#...#..",
        "...#...#..",
        "...#...#..",
        "...#...#..",
        ".###.###..",
        ".###.###..",
        "..........",
    )

private val BLUETOOTH =
    listOf(
        "....#.....",
        "....##....",
        "..#.#.#...",
        "...###....",
        "....#.....",
        "...###....",
        "..#.#.#...",
        "....##....",
        "....#.....",
        "..........",
    )

private val FOREST =
    listOf(
        "..........",
        "..........",
        "..#.......",
        ".###...#..",
        "..#...###.",
        ".###...#..",
        "#####.###.",
        "..#..#####",
        "..#....#..",
        "##########",
    )
