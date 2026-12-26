package dev.androne.aurabox.protocol

import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CommandTest {
    private val examples: Map<Command<*>, String> =
        mapOf(
            SetPower(true) to "E0 01",
            SetPower(false) to "E0 00",
            GetState to "E1",
            GetVersion to "E8",
            SetPairing(true) to "E2 01",
            PlayPause to "E3",
            Next to "E4",
            Previous to "E5",
            SetVolume(16) to "08 10",
            GetVolume to "09",
            SetPlaying(true) to "0A 01",
            GetPlaying to "0B",
            Skip(Skip.To.PREVIOUS) to "12 00",
            Skip(Skip.To.NEXT) to "12 01",
            Skip(Skip.To.PLAY_PAUSE) to "12 02",
            SetSource(SetSource.Source.BLUETOOTH) to "05 00",
            SetSource(SetSource.Source.NONE) to "05 09",
            GetSource to "13",
            GetBattery to "10",
            SetView(View.TEMPERATURE) to "45 01",
            SetView(View.SONG) to "45 0B",
            GetView to "46",
            SetBrightness(0xD2) to "32 D2",
            SetBrightness.ofStep(3) to "32 51",
            SetLamp(LedColor.WHITE) to "47 07",
            SetClock(LocalDateTime.of(2026, 12, 27, 23, 59, 58)) to "18 1A 14 0B 1B 17 3B 3A 01",
            SetAlarm(Alarm(7, 30, isOn = true, scene = 2)) to "43 07 1E 02 FF",
            SetAlarm(Alarm(7, 30, isOn = false)) to "43 07 1E 00 00",
            GetAlarm to "42",
            SetSleepTimer(30) to "40 1E 00 01",
            SetSleepTimer(0) to "40 00 00 00",
            GetSleepTimer to "3E",
            SetFahrenheit(true) to "4C 01",
            GetFahrenheit to "4D",
            SetSound(Sound.BASS_BOOST) to "E6 01",
            SetFilter(3, SetFilter.Filter(1 shl 29, -1, 2, Int.MIN_VALUE, 0x01020304)) to
                "E7 03 00 00 00 20 FF FF FF FF 02 00 00 00 00 00 00 80 04 03 02 01",
        )

    @Test
    fun `commands are written as documented and read back`() {
        for ((command, bytes) in examples) {
            assertContentEquals(hex(bytes), command.toBytes(), "$command")
            assertEquals(command, Command.read(hex(bytes)))
        }
        val picture = Picture { x, y -> LedColor.entries[(x + y) % 8] }
        for (command in listOf(ShowPicture(picture), ShowFrame(11, 255, picture))) {
            assertEquals(command, Command.read(command.toBytes()))
        }
    }

    @Test
    fun `every weekday counts from Sunday`() {
        val monday = LocalDateTime.of(2026, 12, 21, 0, 0)
        val days = List(7) { SetClock(monday.plusDays(it.toLong())).data.last().toInt() }
        assertEquals(listOf(2, 3, 4, 5, 6, 7, 1), days)
    }

    @Test
    fun `what the box refuses is not a command`() {
        val refused =
            listOf("00", "FF", "E0", "E0 02", "E2 07", "45", "45 0C", "47 00", "47 08", "E6 03", "05 03")
        val wrongValues = listOf("43 18 00 00 FF", "43 07 3C 00 FF", "43 07", "18 1A 14 0B 20 00 00 00 01", "E7 04 00")
        for (bytes in refused + wrongValues) assertNull(Command.read(hex(bytes)), bytes)
        assertNull(Command.read(ByteArray(0)))
        assertNull(Command.read(ShowPicture(Picture.BLACK).toBytes().copyOf(54)))
        assertNull(Command.read(ShowFrame(0, 1, Picture.BLACK).toBytes().also { it[5] = 12 }))
    }

    @Test
    fun `values the box does not have cannot be asked`() {
        assertFailsWith<IllegalArgumentException> { SetVolume(17) }
        assertFailsWith<IllegalArgumentException> { SetBrightness(256) }
        assertFailsWith<IllegalArgumentException> { SetBrightness.ofStep(8) }
        assertFailsWith<IllegalArgumentException> { SetLamp(LedColor.BLACK) }
        assertFailsWith<IllegalArgumentException> { Alarm(24, 0, isOn = true) }
    }
}
