package dev.androne.aurabox.drawing

import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Picture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DrawingViewModelTest {
    private class FakeMemory(
        override var pictures: List<Picture> = emptyList(),
    ) : DrawingsMemory

    private val memory = FakeMemory()
    private val shown = mutableListOf<Picture>()
    private val model = DrawingViewModel(memory, shown::add)
    private val picture get() = model.state.value.picture

    private fun stroke(
        color: LedColor,
        vararg dots: Dot,
    ) {
        model.paint(null, dots.first(), color)
        for ((from, to) in dots.toList().zipWithNext()) model.paint(from, to, color)
    }

    @Test
    fun `a fast finger leaves no hole, and goes past the edges`() {
        stroke(LedColor.RED, Dot(0, 0), Dot(9, 9))
        assertEquals(Picture { x, y -> if (x == y) LedColor.RED else LedColor.BLACK }, picture)
        stroke(LedColor.BLUE, Dot(8, 0), Dot(14, 0), Dot(14, 2), Dot(9, 2))
        assertEquals(3, picture.count(LedColor.BLUE))
        assertEquals(picture, shown.last())
    }

    @Test
    fun `undo takes a whole stroke back, and what was cleared`() {
        stroke(LedColor.RED, Dot(0, 0), Dot(0, 9))
        val first = picture
        stroke(LedColor.RED, Dot(0, 4))
        stroke(LedColor.GREEN, Dot(0, 0), Dot(5, 0), Dot(5, 5))
        model.clear()
        assertEquals(Picture.BLACK, picture)
        model.undo()
        model.undo()
        assertEquals(first, picture)
        model.undo()
        assertEquals(Picture.BLACK, picture)
        assertFalse(model.state.value.canUndo)
        model.undo()
        assertEquals(Picture.BLACK, shown.last())
    }

    @Test
    fun `drawings are kept, opened, forgotten and found again`() {
        model.toggleKept()
        assertTrue(
            model.state.value.kept
                .isEmpty(),
            "nothing is drawn",
        )
        stroke(LedColor.RED, Dot(1, 1))
        val first = picture
        model.toggleKept()
        stroke(LedColor.CYAN, Dot(2, 2))
        val second = picture
        model.toggleKept()
        model.replace(first)
        assertEquals(DrawingState(first, listOf(second, first)), DrawingViewModel(memory, {}).state.value)
        model.toggleKept()
        assertEquals(first, picture)
        assertEquals(listOf(second), model.state.value.kept)
        model.undo()
        assertEquals(second, picture)
    }

    @Test
    fun `an empty drawing does not switch the screen off when opened`() {
        model.open()
        assertTrue(shown.isEmpty())
        stroke(LedColor.RED, Dot(1, 1))
        model.open()
        assertEquals(listOf(picture, picture), shown)
    }
}
