package dev.androne.aurabox.protocol

private const val START = 1
private const val END = 2
private const val ESCAPE = 3

/** Bytes of the length and of the sum. */
private const val NUMBER = 2

/** Wraps a command or an answer for the serial port: `01 | length | message | sum | 02`. */
fun frame(message: ByteArray): ByteArray {
    val covered = number(message.size + NUMBER) + message
    val inside = covered + number(sum(covered))
    val frame = ArrayList<Byte>(inside.size + NUMBER)
    frame += START.toByte()
    for (byte in inside) {
        if (byte in START..ESCAPE) {
            frame += ESCAPE.toByte()
            frame += (byte + ESCAPE).toByte()
        } else {
            frame += byte
        }
    }
    frame += END.toByte()
    return frame.toByteArray()
}

/**
 * Finds the messages in what arrives from the serial port, which cuts and joins frames as it likes.
 * Damaged frames are dropped, and so are those longer than [longest] once their escapes are undone.
 */
class FrameReader(
    private val longest: Int = 1024,
) {
    private val inside = ArrayList<Byte>()
    private var isInside = false
    private var isEscaped = false

    /** The messages that [chunk] completes. */
    fun read(chunk: ByteArray): List<ByteArray> = chunk.toList().mapNotNull(::read)

    private fun read(byte: Byte): ByteArray? {
        when (byte.toInt()) {
            START -> {
                inside.clear()
                isInside = true
                isEscaped = false
            }

            END -> {
                if (isInside) {
                    isInside = false
                    return open(inside.toByteArray())
                }
            }

            ESCAPE -> {
                isEscaped = true
            }

            else -> {
                if (isInside) keep(byte)
            }
        }
        return null
    }

    private fun keep(byte: Byte) {
        inside += if (isEscaped) (byte - ESCAPE).toByte() else byte
        isEscaped = false
        if (inside.size > longest) isInside = false
    }
}

private fun open(inside: ByteArray): ByteArray? {
    if (inside.size <= 2 * NUMBER) return null
    val covered = inside.copyOfRange(0, inside.size - NUMBER)
    val isWhole = numberAt(covered, 0) == covered.size && numberAt(inside, covered.size) == sum(covered)
    return if (isWhole) covered.copyOfRange(NUMBER, covered.size) else null
}

private fun sum(bytes: ByteArray): Int = bytes.sumOf { it.toUByte().toInt() } and 0xFFFF

private fun number(value: Int) = bytes(value, value shr 8)

internal fun numberAt(
    bytes: ByteArray,
    index: Int,
): Int = bytes[index].toUByte().toInt() or (bytes[index + 1].toUByte().toInt() shl 8)
