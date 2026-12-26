package dev.androne.aurabox.protocol

/** The answer to [GetVersion]. */
data class FirmwareVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    /** Whether it is the build that takes phone calls. */
    val hasCalls: Boolean,
) {
    internal fun values() = bytes(major, minor, patch, hasCalls.toInt())

    companion object {
        internal fun read(values: ByteArray): FirmwareVersion? {
            if (values.size < 4) return null
            val (major, minor, patch, calls) = values.map { it.toUByte().toInt() }
            return FirmwareVersion(major, minor, patch, calls != 0)
        }
    }
}
