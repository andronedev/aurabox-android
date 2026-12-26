package dev.androne.aurabox.protocol

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class AnswerTest {
    private val state =
        BoxState(
            isOn = true,
            volume = 0x47,
            isPlaying = true,
            view = View.PULSE,
            battery = 6,
            isPlugged = true,
            celsius = -3,
            devices = 2,
            isPairing = false,
            settings = null,
        )
    private val settings = BoxState.Settings(3, LedColor.MAGENTA, Sound.BASS_BOOST, has12Hours = true)

    private val short = "01 01 47 01 08 06 01 FD 02 00"

    private fun <T> read(
        command: Command<T>,
        values: String,
    ): T? {
        val answer = assertIs<Answer.Done>(Answer.read(hex("04 %02X 55 $values".format(command.code))))
        return command.readAnswer(answer.values)
    }

    @Test
    fun `the state of the first beta has no settings`() {
        assertEquals(state, read(GetState, short))
    }

    @Test
    fun `the state has settings, and maybe more after them`() {
        assertEquals(state.copy(settings = settings), read(GetState, "$short 03 05 05"))
        assertEquals(state.copy(settings = settings), read(GetState, "$short 03 05 05 42 43"))
        assertEquals(state, read(GetState, "$short 03 05"))
    }

    @Test
    fun `the state comes back the same`() {
        for (expected in listOf(state, state.copy(settings = settings, celsius = null))) {
            assertEquals(expected, GetState.readAnswer(GetState.answer(expected).values))
        }
    }

    @Test
    fun `what the state does not know is null`() {
        val unknown = read(GetState, "01 00 00 00 20 00 00 80 01 00 00 01 03")
        assertNull(unknown?.celsius)
        assertNull(unknown?.view)
        assertNull(unknown?.settings?.sound)
    }

    @Test
    fun `a short state or one of another version is not read`() {
        assertNull(read(GetState, "01 01 47"))
        assertNull(read(GetState, "02 01 47 01 08 06 01 FD 02 00"))
    }

    @Test
    fun `the other values are read`() {
        assertEquals(4150, read(GetBattery, "36 10"))
        assertEquals(FirmwareVersion(1, 1, 0, hasCalls = true), read(GetVersion, "01 01 00 01"))
        assertEquals(12, read(GetVolume, "0C"))
        assertEquals(true, read(GetPlaying, "01"))
        assertEquals(GetView.PICTURE, read(GetView, "0A"))
        assertEquals(Alarm(7, 30, isOn = true, scene = 1), read(GetAlarm, "07 1E 01 FF"))
        assertEquals(29, read(GetSleepTimer, "1D"))
        assertEquals(false, read(GetFahrenheit, "00"))
        assertNull(read(GetAlarm, "19 00 00 00"))
        assertNull(read(GetBattery, "36"))
    }

    @Test
    fun `a refusal is told from noise`() {
        assertEquals(Answer.Refused(0xE1), Answer.read(hex("04 E1 AA")))
        assertContentEquals(hex("04 E1 AA"), Answer.Refused(0xE1).toBytes())
        for (noise in listOf("04 E1", "05 E1 55", "04 E1 56")) assertNull(Answer.read(hex(noise)), noise)
    }
}
