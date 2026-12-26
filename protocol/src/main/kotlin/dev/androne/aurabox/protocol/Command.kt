package dev.androne.aurabox.protocol

import java.time.LocalDateTime

/** Something to ask the box, whose answer holds a [T]. */
sealed interface Command<out T> {
    val code: Int

    val data: ByteArray get() = NO_BYTES

    /** Null when the values are not those this command is answered with. */
    fun readAnswer(values: ByteArray): T?

    fun toBytes(): ByteArray = bytes(code) + data

    companion object
}

/** A command whose answer only says that it is done. */
sealed interface Order : Command<Unit> {
    override fun readAnswer(values: ByteArray) = Unit
}

// Power, state, music.

data class SetPower(
    val isOn: Boolean,
) : Order {
    override val code get() = Code.SET_POWER
    override val data get() = bytes(isOn.toInt())
}

data object GetState : Command<BoxState> {
    override val code get() = Code.GET_STATE

    override fun readAnswer(values: ByteArray) = BoxState.read(values)

    fun answer(state: BoxState) = Answer.Done(code, state.values())
}

/** Refused by our firmware 1.0.0-beta, and by the original one, which refuses [GetState] too. */
data object GetVersion : Command<FirmwareVersion> {
    override val code get() = Code.GET_VERSION

    override fun readAnswer(values: ByteArray) = FirmwareVersion.read(values)

    fun answer(version: FirmwareVersion) = Answer.Done(code, version.values())
}

data class SetPairing(
    val isOpen: Boolean,
) : Order {
    override val code get() = Code.SET_PAIRING
    override val data get() = bytes(isOpen.toInt())
}

data object PlayPause : Order {
    override val code get() = Code.PLAY_PAUSE
}

data object Next : Order {
    override val code get() = Code.NEXT
}

data object Previous : Order {
    override val code get() = Code.PREVIOUS
}

/** The original firmware accepts it and changes nothing. */
data class SetVolume(
    val step: Int,
) : Order {
    init {
        require(step in 0..STEPS) { "Volume $step" }
    }

    override val code get() = Code.SET_VOLUME
    override val data get() = bytes(step)

    companion object {
        const val STEPS = 16
    }
}

/** From 0 to [SetVolume.STEPS]. */
data object GetVolume : Command<Int> {
    override val code get() = Code.GET_VOLUME

    override fun readAnswer(values: ByteArray) = values.valueAt(0)
}

data class SetPlaying(
    val isPlaying: Boolean,
) : Order {
    override val code get() = Code.SET_PLAYING
    override val data get() = bytes(isPlaying.toInt())
}

data object GetPlaying : Command<Boolean> {
    override val code get() = Code.GET_PLAYING

    override fun readAnswer(values: ByteArray) = values.valueAt(0)?.let { it != 0 }
}

/** The way of the original firmware to do [Previous], [Next] and [PlayPause]. */
data class Skip(
    val to: To,
) : Order {
    enum class To { PREVIOUS, NEXT, PLAY_PAUSE }

    override val code get() = Code.SKIP
    override val data get() = bytes(to.ordinal)
}

/** The way of the original firmware to do [SetPower]. */
data class SetSource(
    val source: Source,
) : Order {
    enum class Source(
        internal val number: Int,
    ) {
        BLUETOOTH(0),
        NONE(9),
    }

    override val code get() = Code.SET_SOURCE
    override val data get() = bytes(source.number)
}

/** Our firmware always answers 0; the original one has more sources. */
data object GetSource : Command<Int> {
    override val code get() = Code.GET_SOURCE

    override fun readAnswer(values: ByteArray) = values.valueAt(0)
}

/** In millivolts. */
data object GetBattery : Command<Int> {
    override val code get() = Code.GET_BATTERY

    override fun readAnswer(values: ByteArray) = if (values.size < 2) null else numberAt(values, 0)

    fun answer(millivolts: Int) = Answer.Done(code, bytes(millivolts, millivolts shr 8))
}

// Screen.

data class SetView(
    val view: View,
) : Order {
    override val code get() = Code.SET_VIEW
    override val data get() = bytes(view.ordinal)
}

/**
 * The number of the view. [PICTURE] also stands for a picture or an animation; only the view of
 * [GetState], which ignores them, tells it from [View.RAIN].
 */
data object GetView : Command<Int> {
    const val PICTURE = 0x0A

    override val code get() = Code.GET_VIEW

    override fun readAnswer(values: ByteArray) = values.valueAt(0)
}

/** From 0 to 255, of which the box makes 8 steps. */
data class SetBrightness(
    val level: Int,
) : Order {
    init {
        require(level in 0..0xFF) { "Brightness $level" }
    }

    override val code get() = Code.SET_BRIGHTNESS
    override val data get() = bytes(level)

    companion object {
        /** The highest step. */
        const val FULL = 7

        /** The level that gives a step of [BoxState.Settings.brightness]. */
        fun ofStep(step: Int): SetBrightness {
            require(step in 0..FULL) { "Step $step" }
            return SetBrightness(27 * step)
        }
    }
}

/** Also shows the lamp. */
data class SetLamp(
    val color: LedColor,
) : Order {
    init {
        require(color != LedColor.BLACK) { "A black lamp" }
    }

    override val code get() = Code.SET_LAMP
    override val data get() = bytes(color.ordinal)
}

/** Stays until a view is asked or a button changes it. */
data class ShowPicture(
    val picture: Picture,
) : Order {
    override val code get() = Code.SHOW_PICTURE
    override val data get() = PICTURE_HEADER + picture.pack()
}

/** One picture of an [Animation]. */
data class ShowFrame(
    val index: Int,
    val tenths: Int,
    val picture: Picture,
) : Order {
    init {
        require(index in 0 until Animation.LONGEST) { "Frame $index" }
        require(tenths in 0..0xFF) { "$tenths tenths of a second" }
    }

    override val code get() = Code.SHOW_FRAME
    override val data get() = PICTURE_HEADER + bytes(index, tenths) + picture.pack()
}

internal val PICTURE_HEADER = bytes(0, Picture.SIZE, Picture.SIZE, 4)

// Clock, alarm, sleep.

/** To the second. */
data class SetClock(
    val time: LocalDateTime,
) : Order {
    override val code get() = Code.SET_CLOCK
    override val data
        get() =
            bytes(
                time.year % 100,
                time.year / 100,
                time.monthValue - 1,
                time.dayOfMonth,
                time.hour,
                time.minute,
                time.second,
                time.dayOfWeek.value % 7 + 1,
            )
}

/** Rings every day with our firmware, once with the original one. */
data class Alarm(
    val hour: Int,
    val minute: Int,
    val isOn: Boolean,
    /** Kept by our firmware, which always rings the same way. */
    val scene: Int = 0,
) {
    init {
        require(hour in 0..23 && minute in 0..59) { "Alarm at $hour:$minute" }
        require(scene in 0..3) { "Scene $scene" }
    }

    internal fun values() = bytes(hour, minute, scene, if (isOn) 0xFF else 0)

    companion object {
        internal fun read(values: ByteArray): Alarm? {
            if (values.size < 4) return null
            val (hour, minute, scene, on) = values.map { it.toUByte().toInt() }
            return if (hour < 24 && minute < 60) Alarm(hour, minute, on != 0, scene and 3) else null
        }
    }
}

data class SetAlarm(
    val alarm: Alarm,
) : Order {
    override val code get() = Code.SET_ALARM
    override val data get() = alarm.values()
}

data object GetAlarm : Command<Alarm> {
    override val code get() = Code.GET_ALARM

    override fun readAnswer(values: ByteArray) = Alarm.read(values)

    fun answer(alarm: Alarm) = Answer.Done(code, alarm.values())
}

/** Standby after some minutes, or never with 0. */
data class SetSleepTimer(
    val minutes: Int,
) : Order {
    init {
        require(minutes in 0..0xFF) { "$minutes minutes" }
    }

    override val code get() = Code.SET_SLEEP_TIMER
    override val data get() = bytes(minutes, 0, (minutes > 0).toInt())
}

/** The minutes left, 0 for none. The original firmware never answers. */
data object GetSleepTimer : Command<Int> {
    override val code get() = Code.GET_SLEEP_TIMER

    override fun readAnswer(values: ByteArray) = values.valueAt(0)
}

data class SetFahrenheit(
    val isFahrenheit: Boolean,
) : Order {
    override val code get() = Code.SET_FAHRENHEIT
    override val data get() = bytes(isFahrenheit.toInt())
}

data object GetFahrenheit : Command<Boolean> {
    override val code get() = Code.GET_FAHRENHEIT

    override fun readAnswer(values: ByteArray) = values.valueAt(0)?.let { it != 0 }
}

// Sound.

data class SetSound(
    val sound: Sound,
) : Order {
    override val code get() = Code.SET_SOUND
    override val data get() = bytes(sound.ordinal)
}

/** One of the four filters of [Sound.FREE], lost when the box switches off. */
data class SetFilter(
    val place: Int,
    val filter: Filter,
) : Order {
    /** Second order, each coefficient out of 2^29. */
    data class Filter(
        val b0: Int,
        val b1: Int,
        val b2: Int,
        val a1: Int,
        val a2: Int,
    )

    init {
        require(place in 0..3) { "Filter $place" }
    }

    override val code get() = Code.SET_FILTER
    override val data
        get() =
            with(filter) { listOf(b0, b1, b2, a1, a2) }.fold(bytes(place)) { data, value ->
                data + bytes(value, value shr 8, value shr 16, value shr 24)
            }
}

internal object Code {
    const val SET_SOURCE = 0x05
    const val SET_VOLUME = 0x08
    const val GET_VOLUME = 0x09
    const val SET_PLAYING = 0x0A
    const val GET_PLAYING = 0x0B
    const val GET_BATTERY = 0x10
    const val SKIP = 0x12
    const val GET_SOURCE = 0x13
    const val SET_CLOCK = 0x18
    const val SET_BRIGHTNESS = 0x32
    const val GET_SLEEP_TIMER = 0x3E
    const val SET_SLEEP_TIMER = 0x40
    const val GET_ALARM = 0x42
    const val SET_ALARM = 0x43
    const val SHOW_PICTURE = 0x44
    const val SET_VIEW = 0x45
    const val GET_VIEW = 0x46
    const val SET_LAMP = 0x47
    const val SHOW_FRAME = 0x49
    const val SET_FAHRENHEIT = 0x4C
    const val GET_FAHRENHEIT = 0x4D
    const val SET_POWER = 0xE0
    const val GET_STATE = 0xE1
    const val SET_PAIRING = 0xE2
    const val PLAY_PAUSE = 0xE3
    const val NEXT = 0xE4
    const val PREVIOUS = 0xE5
    const val SET_SOUND = 0xE6
    const val SET_FILTER = 0xE7
    const val GET_VERSION = 0xE8
}
