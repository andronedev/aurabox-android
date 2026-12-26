package dev.androne.aurabox.link.screen

import dev.androne.aurabox.protocol.BoxState
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.View
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ViewsTest {
    @Test
    fun `every view is drawn at any time, with and without music`() {
        val moments = listOf(0L, 1L, 499L, 86_400_000L, Int.MAX_VALUE * 90L, 1_800_000_000_000L)
        for (view in View.entries) {
            for (moment in moments + List(300) { it * 40L }) {
                draw(view, Scenery(celsius = -12, isFahrenheit = true), moment)
                draw(view, Scenery(music = Music.demo(moment)), moment)
            }
        }
    }

    @Test
    fun `what the box does not tell is not made up`() {
        val state =
            BoxState(
                isOn = true,
                volume = 40,
                isPlaying = false,
                view = View.LAMP,
                battery = 3,
                isPlugged = false,
                celsius = null,
                devices = 1,
                isPairing = false,
                settings = null,
            )
        val scenery = state.scenery(LocalTime.NOON, now = 0)
        assertNull(scenery.lamp)
        assertNull(scenery.music)
        val dashes = draw(View.TEMPERATURE, scenery, 0)
        assertEquals(dashes, draw(View.LAMP, scenery, 0))
        assertNotNull(state.copy(isPlaying = true).scenery(LocalTime.NOON, now = 0).music)
    }

    @Test
    fun `a line of light goes down the sign of Bluetooth`() {
        val still = bluetooth(LedColor.BLUE)
        val lit = bluetooth(LedColor.BLUE, LedColor.CYAN, now = 3 * 90)
        assertEquals(LedColor.CYAN, lit[4, 3])
        assertEquals(still, bluetooth(LedColor.BLUE, LedColor.CYAN, now = 12 * 90))
        assertEquals(LedColor.BLACK, still[0, 0])
    }
}
