package dev.androne.aurabox.protocol

internal val NO_BYTES = ByteArray(0)

internal fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

/** The byte at [index] as a number from 0 to 255, or null past the end. */
internal fun ByteArray.valueAt(index: Int): Int? = getOrNull(index)?.toUByte()?.toInt()

internal fun Boolean.toInt() = if (this) 1 else 0
