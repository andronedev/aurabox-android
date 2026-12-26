package dev.androne.aurabox.home

import androidx.compose.animation.core.snap
import androidx.compose.runtime.MonotonicFrameClock
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Picture
import dev.androne.aurabox.protocol.View
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Every frame comes at once. */
private object FramesNow : MonotonicFrameClock {
    override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(System.nanoTime())
}

class ViewSwipeTest {
    private val swipe = ViewSwipe(View.SONG)

    private fun picture() =
        swipe.picture { view ->
            Picture { _, _ ->
                if (view ==
                    View.SONG
                ) {
                    LedColor.RED
                } else {
                    LedColor.BLUE
                }
            }
        }

    @Test
    fun `the next view comes from the right, behind a dark column`() {
        swipe.drag(-4f)
        assertEquals("1111110444", picture().toString().take(10))
        assertEquals(View.SONG, swipe.nearest)
        swipe.drag(-3f)
        assertEquals(View.CLOCK, swipe.nearest)
        swipe.drag(10f)
        assertEquals("4401111111", picture().toString().take(10))
    }

    @Test
    fun `it goes on when the finger went far or fast enough`() =
        runBlocking(FramesNow) {
            swipe.drag(-2f)
            assertNull(swipe.release(0f))
            swipe.drag(-4f)
            assertEquals(View.CLOCK, swipe.release(-60f))
            assertEquals("1111044444", picture().toString().take(10), "nothing jumps")
            swipe.settle(snap())
            assertEquals(0, swipe.shift)
            swipe.drag(5f)
            assertNull(swipe.release(-60f))
            swipe.settle(snap())
            swipe.drag(5f)
            assertEquals(View.SONG, swipe.release(0f))
        }

    @Test
    fun `a finger that does not wait loses no view`() {
        swipe.drag(-4f)
        swipe.release(0f)
        swipe.drag(-4f)
        assertEquals(View.TEMPERATURE, swipe.release(-60f))
    }
}
