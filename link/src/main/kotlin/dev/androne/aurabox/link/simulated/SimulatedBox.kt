package dev.androne.aurabox.link.simulated

import dev.androne.aurabox.link.screen.Music
import dev.androne.aurabox.link.screen.Scenery
import dev.androne.aurabox.link.screen.draw
import dev.androne.aurabox.protocol.Alarm
import dev.androne.aurabox.protocol.Answer
import dev.androne.aurabox.protocol.BoxState
import dev.androne.aurabox.protocol.Command
import dev.androne.aurabox.protocol.FirmwareVersion
import dev.androne.aurabox.protocol.GetAlarm
import dev.androne.aurabox.protocol.GetBattery
import dev.androne.aurabox.protocol.GetFahrenheit
import dev.androne.aurabox.protocol.GetPlaying
import dev.androne.aurabox.protocol.GetSleepTimer
import dev.androne.aurabox.protocol.GetSource
import dev.androne.aurabox.protocol.GetState
import dev.androne.aurabox.protocol.GetVersion
import dev.androne.aurabox.protocol.GetView
import dev.androne.aurabox.protocol.GetVolume
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Next
import dev.androne.aurabox.protocol.Order
import dev.androne.aurabox.protocol.Picture
import dev.androne.aurabox.protocol.PlayPause
import dev.androne.aurabox.protocol.Previous
import dev.androne.aurabox.protocol.SetAlarm
import dev.androne.aurabox.protocol.SetBrightness
import dev.androne.aurabox.protocol.SetClock
import dev.androne.aurabox.protocol.SetFahrenheit
import dev.androne.aurabox.protocol.SetFilter
import dev.androne.aurabox.protocol.SetLamp
import dev.androne.aurabox.protocol.SetPairing
import dev.androne.aurabox.protocol.SetPlaying
import dev.androne.aurabox.protocol.SetPower
import dev.androne.aurabox.protocol.SetSleepTimer
import dev.androne.aurabox.protocol.SetSound
import dev.androne.aurabox.protocol.SetSource
import dev.androne.aurabox.protocol.SetView
import dev.androne.aurabox.protocol.SetVolume
import dev.androne.aurabox.protocol.ShowFrame
import dev.androne.aurabox.protocol.ShowPicture
import dev.androne.aurabox.protocol.Skip
import dev.androne.aurabox.protocol.Sound
import dev.androne.aurabox.protocol.View
import dev.androne.aurabox.protocol.read
import java.time.Duration
import java.time.LocalDateTime

private const val PAIRING_TIME = 180_000L
private const val MINUTE = 60_000L
private const val TENTH = 100L

/**
 * A box that answers as our firmware does, for the tests and for those who have none. It does not
 * ring, and a phone is always there to play its music.
 *
 * @param clock milliseconds that never go back.
 */
class SimulatedBox(
    private val clock: () -> Long,
) {
    private data class Settings(
        val time: LocalDateTime,
        val at: Long,
    )

    private var isOn = true

    /** How many times it went to standby, which hangs up on the phones. */
    @get:Synchronized
    var standbys = 0
        get() {
            follow()
            return field
        }
        private set
    private var volume = 72
    private var songStart: Long? = null
    private var view = View.CLOCK
    private var brightness = SetBrightness.FULL
    private var lamp = LedColor.YELLOW
    private var sound = Sound.NORMAL
    private var isFahrenheit = false
    private var alarm = Alarm(7, 0, isOn = false)
    private var clockSetting: Settings? = null
    private var sleepAt: Long? = null
    private var pairingUntil: Long? = null
    private var pictures = emptyMap<Int, Picture>()
    private var picturesSince = 0L
    private var pictureTenths = 1

    /** What the screen shows now, black in standby. A real box never tells it. */
    @Synchronized
    fun screen(): Picture {
        val now = follow()
        if (!isOn) return Picture.BLACK
        if (pictures.isEmpty()) return draw(view, scenery(now), now)
        val index = (now - picturesSince) / (pictureTenths.coerceAtLeast(1) * TENTH) % pictures.size
        return pictures.toSortedMap().values.elementAt(index.toInt())
    }

    /** The answer to the command in [message], both without their frames. */
    @Synchronized
    fun answer(message: ByteArray): ByteArray {
        val code = message.firstOrNull()?.toUByte()?.toInt() ?: 0
        val command = Command.read(message) ?: return Answer.Refused(code).toBytes()
        val now = follow()
        val answer =
            when (command) {
                is Order -> Answer.Done(code).also { obey(command, now) }
                GetState -> GetState.answer(state())
                GetVersion -> GetVersion.answer(VERSION)
                GetBattery -> GetBattery.answer(BATTERY)
                GetAlarm -> GetAlarm.answer(alarm)
                GetVolume -> done(code, (volume * SetVolume.STEPS + BoxState.FULL_VOLUME - 1) / BoxState.FULL_VOLUME)
                GetPlaying -> done(code, if (songStart != null) 1 else 0)
                GetSource -> done(code, 0)
                GetView -> done(code, if (pictures.isEmpty()) view.ordinal else GetView.PICTURE)
                GetSleepTimer -> done(code, sleepAt?.let { ((it - now + MINUTE - 1) / MINUTE).toInt() } ?: 0)
                GetFahrenheit -> done(code, if (isFahrenheit) 1 else 0)
            }
        return answer.toBytes()
    }

    private fun done(
        code: Int,
        value: Int,
    ) = Answer.Done(code, byteArrayOf(value.toByte()))

    private fun obey(
        order: Order,
        now: Long,
    ) {
        when (order) {
            is SetPower -> setPower(order.isOn)
            is SetSource -> setPower(order.source == SetSource.Source.BLUETOOTH)
            is SetPairing -> setPairing(order.isOpen, now)
            is SetVolume -> volume = order.step * BoxState.FULL_VOLUME / SetVolume.STEPS
            is SetPlaying -> setPlaying(order.isPlaying, now)
            PlayPause -> setPlaying(songStart == null, now)
            Next, Previous -> restartSong(now)
            is Skip -> if (order.to == Skip.To.PLAY_PAUSE) setPlaying(songStart == null, now) else restartSong(now)
            is SetView -> show(order.view)
            is SetLamp -> show(View.LAMP).also { lamp = order.color }
            is SetBrightness -> brightness = (order.level * 8 / 211).coerceAtMost(SetBrightness.FULL)
            is ShowPicture -> addPicture(0, 0, order.picture, now)
            is ShowFrame -> addPicture(order.index, order.tenths, order.picture, now)
            is SetClock -> clockSetting = Settings(order.time, now)
            is SetAlarm -> alarm = order.alarm
            is SetSleepTimer -> sleepAt = if (order.minutes == 0) null else now + order.minutes * MINUTE
            is SetFahrenheit -> isFahrenheit = order.isFahrenheit
            is SetSound -> sound = order.sound
            is SetFilter -> Unit
        }
    }

    private fun setPower(isOn: Boolean) {
        if (isOn == this.isOn) return
        this.isOn = isOn
        sleepAt = null
        pairingUntil = null
        if (!isOn) {
            songStart = null
            standbys++
        }
    }

    private fun setPairing(
        isOpen: Boolean,
        now: Long,
    ) {
        if (isOpen) setPower(true)
        pairingUntil = if (isOpen) now + PAIRING_TIME else null
    }

    /** Music wakes the box. */
    private fun setPlaying(
        isPlaying: Boolean,
        now: Long,
    ) {
        if (isPlaying) setPower(true)
        songStart = if (isPlaying) songStart ?: now else null
    }

    private fun restartSong(now: Long) {
        if (songStart != null) songStart = now
    }

    private fun show(view: View) {
        this.view = view
        pictures = emptyMap()
    }

    private fun addPicture(
        index: Int,
        tenths: Int,
        picture: Picture,
        now: Long,
    ) {
        if (index == 0) pictures = emptyMap()
        if (pictures.isEmpty()) picturesSince = now
        pictureTenths = tenths
        pictures = pictures + (index to picture)
    }

    /** Does what was due since the last time, and tells the time. */
    private fun follow(): Long {
        val now = clock()
        if (sleepAt.let { it != null && now >= it }) setPower(false)
        if (pairingUntil.let { it != null && now >= it }) pairingUntil = null
        return now
    }

    private fun scenery(now: Long) =
        Scenery(
            time = clockSetting?.let { it.time.plus(Duration.ofMillis(now - it.at)).toLocalTime() },
            celsius = CELSIUS,
            isFahrenheit = isFahrenheit,
            lamp = lamp,
            music = songStart?.let { Music.demo(now - it) },
        )

    private fun state() =
        BoxState(
            isOn = isOn,
            volume = volume,
            isPlaying = songStart != null,
            view = view,
            battery = 5,
            isPlugged = false,
            celsius = CELSIUS,
            devices = 1,
            isPairing = pairingUntil != null,
            settings = BoxState.Settings(brightness, lamp, sound, has12Hours = false),
        )

    private companion object {
        val VERSION = FirmwareVersion(1, 1, 0, hasCalls = false)
        const val CELSIUS = 21
        const val BATTERY = 3_880
    }
}
