package dev.androne.aurabox.protocol

/** All the screen can show: each of its three LEDs is on or off, in the order of their bits. */
enum class LedColor {
    BLACK,
    RED,
    GREEN,
    YELLOW,
    BLUE,
    MAGENTA,
    CYAN,
    WHITE,
}

/** What the screen shows: [SIZE] rows of [SIZE] dots, from the top left. */
class Picture private constructor(
    private val dots: List<LedColor>,
) {
    operator fun get(
        x: Int,
        y: Int,
    ): LedColor {
        require(x in 0 until SIZE && y in 0 until SIZE) { "No dot at $x, $y" }
        return dots[y * SIZE + x]
    }

    /** The same picture with one dot changed. */
    fun with(
        x: Int,
        y: Int,
        color: LedColor,
    ): Picture = Picture { atX, atY -> if (atX == x && atY == y) color else get(atX, atY) }

    /** How many dots have this [color]. */
    fun count(color: LedColor): Int = dots.count { it == color }

    /** Two dots in a byte, the first in the low half. */
    fun pack(): ByteArray =
        ByteArray(PACKED_SIZE) { (dots[2 * it].ordinal or (dots[2 * it + 1].ordinal shl 4)).toByte() }

    override fun equals(other: Any?) = other is Picture && dots == other.dots

    override fun hashCode() = dots.hashCode()

    override fun toString() = dots.chunked(SIZE).joinToString("\n") { row -> row.joinToString("") { "${it.ordinal}" } }

    companion object {
        const val SIZE = 10
        const val PACKED_SIZE = SIZE * SIZE / 2

        val BLACK = Picture { _, _ -> LedColor.BLACK }

        operator fun invoke(color: (x: Int, y: Int) -> LedColor) =
            Picture(List(SIZE * SIZE) { color(it % SIZE, it / SIZE) })

        /** Null unless there are [PACKED_SIZE] bytes. */
        fun unpack(bytes: ByteArray): Picture? {
            if (bytes.size != PACKED_SIZE) return null
            return Picture { x, y ->
                val dot = y * SIZE + x
                LedColor.entries[bytes[dot / 2].toInt() shr (dot % 2 * 4) and 7]
            }
        }
    }
}

/** Pictures that follow each other in a loop, each for [tenths] of a second. */
data class Animation(
    val pictures: List<Picture>,
    val tenths: Int,
) {
    init {
        require(pictures.size in 1..LONGEST) { "${pictures.size} pictures" }
        require(tenths in 1..0xFF) { "$tenths tenths of a second" }
    }

    /** To send in this order: the first one starts the animation. */
    fun commands(): List<ShowFrame> = pictures.mapIndexed { index, picture -> ShowFrame(index, tenths, picture) }

    companion object {
        const val LONGEST = 12
    }
}
