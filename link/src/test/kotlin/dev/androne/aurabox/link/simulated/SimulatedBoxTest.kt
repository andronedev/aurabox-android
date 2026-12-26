package dev.androne.aurabox.link.simulated

import dev.androne.aurabox.link.BoxLink
import dev.androne.aurabox.link.LinkException
import dev.androne.aurabox.protocol.Alarm
import dev.androne.aurabox.protocol.Animation
import dev.androne.aurabox.protocol.Answer
import dev.androne.aurabox.protocol.BoxState
import dev.androne.aurabox.protocol.GetAlarm
import dev.androne.aurabox.protocol.GetSleepTimer
import dev.androne.aurabox.protocol.GetState
import dev.androne.aurabox.protocol.GetView
import dev.androne.aurabox.protocol.GetVolume
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Picture
import dev.androne.aurabox.protocol.PlayPause
import dev.androne.aurabox.protocol.SetAlarm
import dev.androne.aurabox.protocol.SetBrightness
import dev.androne.aurabox.protocol.SetClock
import dev.androne.aurabox.protocol.SetLamp
import dev.androne.aurabox.protocol.SetPairing
import dev.androne.aurabox.protocol.SetPower
import dev.androne.aurabox.protocol.SetSleepTimer
import dev.androne.aurabox.protocol.SetSound
import dev.androne.aurabox.protocol.SetView
import dev.androne.aurabox.protocol.SetVolume
import dev.androne.aurabox.protocol.ShowPicture
import dev.androne.aurabox.protocol.Sound
import dev.androne.aurabox.protocol.View
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SimulatedBoxTest {
    private var now = 1_000L
    private val box = SimulatedBox { now }

    private fun TestScope.link() = BoxLink(SimulatedTransport(box), backgroundScope)

    @Test
    fun `what is set is read back`() =
        runTest {
            val link = link()
            for (step in 0..SetVolume.STEPS) {
                link.send(SetVolume(step))
                assertEquals(step, link.send(GetVolume))
            }
            for (step in 0..SetBrightness.FULL) {
                link.send(SetBrightness.ofStep(step))
                assertEquals(
                    step,
                    link
                        .send(GetState)
                        .settings
                        ?.brightness,
                )
            }
            link.send(SetSound(Sound.BASS_BOOST))
            link.send(SetLamp(LedColor.CYAN))
            val state = link.send(GetState)
            assertEquals(BoxState.Settings(7, LedColor.CYAN, Sound.BASS_BOOST, false), state.settings)
            assertEquals(View.LAMP, state.view)
            assertEquals(Picture { _, _ -> LedColor.CYAN }, box.screen())
            val alarm = Alarm(6, 45, isOn = true, scene = 1)
            link.send(SetAlarm(alarm))
            assertEquals(alarm, link.send(GetAlarm))
        }

    @Test
    fun `the clock shows its time, and dashes before`() =
        runTest {
            val link = link()
            val unset = box.screen()
            link.send(SetClock(LocalDateTime.of(2026, 12, 26, 17, 42, 30)))
            assertNotEquals(unset, box.screen())
            assertEquals(
                """
                0070007770
                0770000070
                0070000070
                0070000070
                0777000070
                0606446660
                0606000060
                0666006660
                0006006000
                0006006660
                """.trimIndent(),
                box.screen().toString(),
            )
            now += 60_000
            assertEquals("0006006660", box.screen().toString().takeLast(10))
        }

    @Test
    fun `an animation loops until a view is asked`() =
        runTest {
            val link = link()
            val pictures = listOf(LedColor.RED, LedColor.GREEN, LedColor.BLUE).map { Picture { _, _ -> it } }
            Animation(pictures, tenths = 2).commands().forEach { link.post(it) }
            val seen = List(4) { box.screen().also { now += 200 } }
            assertEquals(pictures + pictures.first(), seen)
            assertEquals(GetView.PICTURE, link.send(GetView))
            assertEquals(View.CLOCK, link.send(GetState).view)

            link.send(ShowPicture(pictures[2]))
            assertEquals(pictures[2], box.screen())
            link.send(SetView(View.RAINBOW))
            assertEquals(View.RAINBOW.ordinal, link.send(GetView))
        }

    @Test
    fun `standby is dark, hangs up and still listens`() =
        runTest {
            val link = link()
            link.send(PlayPause)
            assertTrue(link.send(GetState).isPlaying)
            assertFailsWith<LinkException.Closed> { link.send(SetPower(false)) }
            assertEquals(Picture.BLACK, box.screen())
            val again = link()
            val state = again.send(GetState)
            assertFalse(state.isOn || state.isPlaying)
            again.send(SetPower(true))
            assertNotEquals(Picture.BLACK, box.screen())
        }

    @Test
    fun `the sleep timer and the pairing end by themselves`() =
        runTest {
            val link = link()
            link.send(SetSleepTimer(5))
            link.send(SetPairing(true))
            now += 61_000
            assertEquals(4, link.send(GetSleepTimer))
            assertTrue(link.send(GetState).isPairing)
            now += 120_000
            assertFalse(link.send(GetState).isPairing)
            now += 120_000
            assertFailsWith<LinkException.Closed> { link.send(GetState) }
            assertFalse(link().send(GetState).isOn)
        }

    @Test
    fun `an unknown command is refused`() {
        assertContentEquals(Answer.Refused(0xF0).toBytes(), box.answer(byteArrayOf(0xF0.toByte())))
    }

    @Test
    fun `a closed connection answers no more, another one does`() =
        runTest {
            val first = link()
            first.close()
            assertFailsWith<LinkException.Closed> { first.send(GetState) }
            assertTrue(link().send(GetState).isOn)
        }
}
