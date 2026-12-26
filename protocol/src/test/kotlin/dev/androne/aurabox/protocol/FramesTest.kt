package dev.androne.aurabox.protocol

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class FramesTest {
    private val temperature = hex("01 04 00 45 03 04 4A 00 02")

    /** It escapes 04 too, which nothing asks for and which reads the same. */
    private val documented = hex("01 03 07 00 45 03 04 4A 00 02")

    private fun FrameReader.readAll(vararg chunks: ByteArray) = chunks.flatMap(::read).map { it.toList() }

    @Test
    fun `the example of the documentation is written and read`() {
        assertContentEquals(temperature, frame(hex("45 01")))
        assertEquals(listOf(hex("45 01").toList()), FrameReader().readAll(temperature))
        assertEquals(listOf(hex("45 01").toList()), FrameReader().readAll(documented))
    }

    @Test
    fun `every byte survives the escaping`() {
        val message = ByteArray(256) { it.toByte() }
        val frame = frame(message)
        assertEquals(1, frame.count { it.toInt() == 1 })
        assertEquals(1, frame.count { it.toInt() == 2 })
        assertEquals(listOf(message.toList()), FrameReader().readAll(frame))
    }

    @Test
    fun `frames cut anywhere are put back together`() {
        for (cut in temperature.indices) {
            val messages =
                FrameReader().readAll(
                    temperature.copyOfRange(0, cut),
                    temperature.copyOfRange(cut, temperature.size),
                )
            assertEquals(listOf(hex("45 01").toList()), messages, "cut at $cut")
        }
    }

    @Test
    fun `frames that arrive together are told apart`() {
        val chunk = temperature + hex("99 03 07") + frame(hex("E1")) + frame(hex("46"))
        assertEquals(listOf(hex("45 01"), hex("E1"), hex("46")).map { it.toList() }, FrameReader().readAll(chunk))
    }

    @Test
    fun `a damaged byte loses its frame and not the next one`() {
        for (place in temperature.indices) {
            for (bit in 0 until 8) {
                val damaged = temperature.copyOf()
                damaged[place] = (damaged[place].toInt() xor (1 shl bit)).toByte()
                val messages = FrameReader().readAll(damaged, frame(hex("E1")))
                assertEquals(listOf(hex("E1").toList()), messages, "bit $bit of byte $place")
            }
        }
    }

    @Test
    fun `frames that are empty, short or endless are dropped`() {
        val reader = FrameReader(longest = 96)
        assertEquals(emptyList(), reader.readAll(hex("01 02 01 04 02 01 04 00 04 00 02 02 02")))
        assertEquals(emptyList(), reader.readAll(hex("01"), ByteArray(500) { 7 }, hex("02")))
        assertEquals(emptyList(), reader.readAll(frame(ByteArray(200))))
        assertEquals(1, reader.readAll(temperature).size)
    }

    @Test
    fun `noise never breaks the reader`() {
        val random = Random(1)
        val reader = FrameReader()
        repeat(2_000) { reader.read(random.nextBytes(random.nextInt(40))) }
        reader.read(hex("02"))
        assertEquals(1, reader.readAll(temperature).size)
    }
}
