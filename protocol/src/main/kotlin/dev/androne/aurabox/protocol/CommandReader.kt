package dev.androne.aurabox.protocol

import java.time.DateTimeException
import java.time.LocalDateTime

/** The command in these bytes, or null when the box would refuse them. */
fun Command.Companion.read(message: ByteArray): Command<*>? {
    val code = message.valueAt(0) ?: return null
    val data = message.copyOfRange(1, message.size)
    val value = data.valueAt(0)
    return when (code) {
        Code.GET_STATE -> GetState
        Code.GET_VERSION -> GetVersion
        Code.PLAY_PAUSE -> PlayPause
        Code.NEXT -> Next
        Code.PREVIOUS -> Previous
        Code.GET_VOLUME -> GetVolume
        Code.GET_PLAYING -> GetPlaying
        Code.GET_BATTERY -> GetBattery
        Code.GET_SOURCE -> GetSource
        Code.GET_VIEW -> GetView
        Code.GET_ALARM -> GetAlarm
        Code.GET_SLEEP_TIMER -> GetSleepTimer
        Code.GET_FAHRENHEIT -> GetFahrenheit
        Code.SET_CLOCK -> readClock(data)
        Code.SET_ALARM -> Alarm.read(data)?.let(::SetAlarm)
        Code.SET_SLEEP_TIMER -> readSleepTimer(data)
        Code.SHOW_PICTURE -> readPicture(data, PICTURE_HEADER.size)?.let(::ShowPicture)
        Code.SHOW_FRAME -> readFrame(data)
        Code.SET_FILTER -> readFilter(data)
        else -> value?.let { readSetting(code, it) }
    }
}

/** The commands that take a single byte. */
private fun readSetting(
    code: Int,
    value: Int,
): Command<*>? =
    when (code) {
        Code.SET_POWER -> {
            readSwitch(value)?.let(::SetPower)
        }

        Code.SET_PAIRING -> {
            readSwitch(value)?.let(::SetPairing)
        }

        Code.SET_VOLUME -> {
            SetVolume(value.coerceAtMost(SetVolume.STEPS))
        }

        Code.SET_PLAYING -> {
            SetPlaying(value != 0)
        }

        Code.SKIP -> {
            Skip(Skip.To.entries.getOrElse(value) { Skip.To.PLAY_PAUSE })
        }

        Code.SET_SOURCE -> {
            SetSource.Source.entries
                .find { it.number == value }
                ?.let(::SetSource)
        }

        Code.SET_VIEW -> {
            View.entries.getOrNull(value)?.let(::SetView)
        }

        Code.SET_BRIGHTNESS -> {
            SetBrightness(value)
        }

        Code.SET_LAMP -> {
            LedColor.entries
                .getOrNull(value)
                ?.takeIf { it != LedColor.BLACK }
                ?.let(::SetLamp)
        }

        Code.SET_FAHRENHEIT -> {
            SetFahrenheit(value != 0)
        }

        Code.SET_SOUND -> {
            Sound.entries.getOrNull(value)?.let(::SetSound)
        }

        else -> {
            null
        }
    }

private fun readSwitch(value: Int): Boolean? = if (value in 0..1) value == 1 else null

private fun readClock(data: ByteArray): SetClock? {
    if (data.size < 7) return null
    val (year, century, month, day, hour) = data.map { it.toUByte().toInt() }
    return try {
        SetClock(LocalDateTime.of(century * 100 + year, month + 1, day, hour, data[5].toInt(), data[6].toInt()))
    } catch (_: DateTimeException) {
        null
    }
}

private fun readSleepTimer(data: ByteArray): SetSleepTimer? {
    val minutes = data.valueAt(0) ?: return null
    val isStarted = data.valueAt(2) ?: return null
    return SetSleepTimer(if (isStarted == 0) 0 else minutes)
}

private fun readPicture(
    data: ByteArray,
    start: Int,
): Picture? = if (data.size < start) null else Picture.unpack(data.copyOfRange(start, data.size))

private fun readFrame(data: ByteArray): ShowFrame? {
    val picture = readPicture(data, PICTURE_HEADER.size + 2) ?: return null
    val index = data[PICTURE_HEADER.size].toUByte().toInt()
    val tenths = data[PICTURE_HEADER.size + 1].toUByte().toInt()
    return if (index < Animation.LONGEST) ShowFrame(index, tenths, picture) else null
}

private fun readFilter(data: ByteArray): SetFilter? {
    val place = data.valueAt(0)?.takeIf { it in 0..3 } ?: return null
    if (data.size != 21) return null
    val (b0, b1, b2, a1, a2) = List(5) { numberAt(data, 1 + 4 * it) or (numberAt(data, 3 + 4 * it) shl 16) }
    return SetFilter(place, SetFilter.Filter(b0, b1, b2, a1, a2))
}
