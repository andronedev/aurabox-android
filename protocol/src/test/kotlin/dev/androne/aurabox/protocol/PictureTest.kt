package dev.androne.aurabox.protocol

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class PictureTest {
    @Test
    fun `the first dot is in the low half, row by row`() {
        val picture =
            Picture.BLACK
                .with(0, 0, LedColor.RED)
                .with(1, 0, LedColor.GREEN)
                .with(0, 1, LedColor.BLUE)
                .with(9, 9, LedColor.WHITE)
        val expected = ByteArray(50)
        expected[0] = 0x21
        expected[5] = 0x04
        expected[49] = 0x70
        assertContentEquals(expected, picture.pack())
    }

    @Test
    fun `pictures come back the same`() {
        val random = Random(2)
        repeat(100) {
            val picture = Picture { _, _ -> LedColor.entries.random(random) }
            assertEquals(picture, Picture.unpack(picture.pack()))
        }
    }

    @Test
    fun `a picture has exactly fifty bytes`() {
        assertNull(Picture.unpack(ByteArray(49)))
        assertNull(Picture.unpack(ByteArray(51)))
    }

    @Test
    fun `an animation is sent from its first picture`() {
        val animation = Animation(listOf(Picture.BLACK, Picture { _, _ -> LedColor.CYAN }), tenths = 5)
        val (first, second) = animation.commands()
        assertContentEquals(hex("49 00 0A 0A 04 00 05"), first.toBytes().copyOf(7))
        assertContentEquals(hex("49 00 0A 0A 04 01 05 66"), second.toBytes().copyOf(8))
        assertEquals(57, first.toBytes().size)
    }

    @Test
    fun `an animation has one to twelve pictures`() {
        assertFailsWith<IllegalArgumentException> { Animation(emptyList(), 1) }
        assertFailsWith<IllegalArgumentException> { Animation(List(13) { Picture.BLACK }, 1) }
    }
}
