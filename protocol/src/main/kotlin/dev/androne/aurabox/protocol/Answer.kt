package dev.androne.aurabox.protocol

private const val ANSWER = 0x04
private const val DONE = 0x55
private const val REFUSED = 0xAA
private const val HEADER = 3

/** What the box says to the command [code]. */
sealed interface Answer {
    val code: Int

    fun toBytes(): ByteArray

    class Done(
        override val code: Int,
        val values: ByteArray = NO_BYTES,
    ) : Answer {
        override fun toBytes() = bytes(ANSWER, code, DONE) + values
    }

    /** The box does not know the command, or not with these values. */
    data class Refused(
        override val code: Int,
    ) : Answer {
        override fun toBytes() = bytes(ANSWER, code, REFUSED)
    }

    companion object {
        /** Null for anything that is not an answer. */
        fun read(message: ByteArray): Answer? {
            if (message.size < HEADER || message.valueAt(0) != ANSWER) return null
            val code = message[1].toUByte().toInt()
            return when (message.valueAt(2)) {
                DONE -> Done(code, message.copyOfRange(HEADER, message.size))
                REFUSED -> Refused(code)
                else -> null
            }
        }
    }
}
