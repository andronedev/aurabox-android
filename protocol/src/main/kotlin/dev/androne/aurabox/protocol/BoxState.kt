package dev.androne.aurabox.protocol

private const val VERSION = 1
private const val UNKNOWN_CELSIUS = -128
private const val SIZE_WITH_SETTINGS = 13

/** In the order of their numbers. The original firmware knows those up to [COUNTDOWN]. */
enum class View { CLOCK, TEMPERATURE, LAMP, MUSIC, FOREST, PARTY, RAINBOW, COUNTDOWN, PULSE, FIRE, RAIN, SONG }

/** In the order of their numbers. [FREE] is the one [SetFilter] tunes. */
enum class Sound { NORMAL, BASS_BOOST, FREE }

/** The answer to [GetState]. */
data class BoxState(
    val isOn: Boolean,
    /** From 0 to [FULL_VOLUME], finer than the steps of [SetVolume]. */
    val volume: Int,
    val isPlaying: Boolean,
    /** Null for a view this version does not know. */
    val view: View?,
    /** From 0 to [FULL_BATTERY]. */
    val battery: Int,
    val isPlugged: Boolean,
    /** Null while the box does not know it. */
    val celsius: Int?,
    /** How many devices are connected, this one included. */
    val devices: Int,
    val isPairing: Boolean,
    /** Null with the firmware 1.0.0-beta: they came with 1.1.0. */
    val settings: Settings?,
) {
    data class Settings(
        /** From 0 to [SetBrightness.FULL]. */
        val brightness: Int,
        val lamp: LedColor,
        /** Null for a sound this version does not know. */
        val sound: Sound?,
        val has12Hours: Boolean,
    )

    internal fun values(): ByteArray {
        val state =
            bytes(
                VERSION,
                isOn.toInt(),
                volume,
                isPlaying.toInt(),
                view?.ordinal ?: 0xFF,
                battery,
                isPlugged.toInt(),
                celsius ?: UNKNOWN_CELSIUS,
                devices,
                isPairing.toInt(),
            )
        return state + (settings?.values() ?: NO_BYTES)
    }

    private fun Settings.values() = bytes(brightness, lamp.ordinal, (sound?.ordinal ?: 3) or (has12Hours.toInt() shl 2))

    companion object {
        const val FULL_VOLUME = 127
        const val FULL_BATTERY = 6

        /** Bytes after the known ones are left alone: later firmwares may add some. */
        internal fun read(values: ByteArray): BoxState? {
            if (values.size < 10 || values.valueAt(0) != VERSION) return null
            val numbers = values.map { it.toUByte().toInt() }
            return BoxState(
                isOn = numbers[1] != 0,
                volume = numbers[2],
                isPlaying = numbers[3] != 0,
                view = View.entries.getOrNull(numbers[4]),
                battery = numbers[5],
                isPlugged = numbers[6] != 0,
                celsius = values[7].toInt().takeIf { it != UNKNOWN_CELSIUS },
                devices = numbers[8],
                isPairing = numbers[9] != 0,
                settings = if (values.size >= SIZE_WITH_SETTINGS) readSettings(numbers) else null,
            )
        }

        private fun readSettings(numbers: List<Int>) =
            Settings(
                brightness = numbers[10],
                lamp = LedColor.entries[numbers[11] and 7],
                sound = Sound.entries.getOrNull(numbers[12] and 3),
                has12Hours = numbers[12] and 4 != 0,
            )
    }
}
