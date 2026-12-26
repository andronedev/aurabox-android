package dev.androne.aurabox.link

import dev.androne.aurabox.protocol.Answer
import dev.androne.aurabox.protocol.FrameReader
import dev.androne.aurabox.protocol.GetBattery
import dev.androne.aurabox.protocol.GetState
import dev.androne.aurabox.protocol.GetVolume
import dev.androne.aurabox.protocol.Next
import dev.androne.aurabox.protocol.PlayPause
import dev.androne.aurabox.protocol.frame
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BoxLinkTest {
    /** Answers only what the test tells it to. */
    private class ManualTransport : Transport {
        private val reader = FrameReader()
        private val chunks = Channel<ByteArray>(Channel.UNLIMITED)
        val codes = mutableListOf<Int>()
        var isBroken = false

        override val incoming = chunks.consumeAsFlow()

        override suspend fun write(bytes: ByteArray) {
            if (isBroken) throw IOException("Broken")
            codes += reader.read(bytes).map { it[0].toUByte().toInt() }
        }

        override fun close() {
            chunks.close()
        }

        fun answer(answer: Answer) = receive(frame(answer.toBytes()))

        fun receive(chunk: ByteArray) {
            chunks.trySend(chunk)
        }

        fun fail() {
            chunks.close(IOException("Out of range"))
        }
    }

    private val transport = ManualTransport()

    private fun TestScope.link() = BoxLink(transport, backgroundScope)

    private fun volume(value: Int) = Answer.Done(GetVolume.code, byteArrayOf(value.toByte()))

    @Test
    fun `commands wait for their turn and get their own answer`() =
        runTest {
            val link = link()
            val volume = async { link.send(GetVolume) }
            val battery = async { link.send(GetBattery) }
            runCurrent()
            assertEquals(listOf(GetVolume.code), transport.codes)
            transport.answer(volume(9))
            runCurrent()
            assertEquals(listOf(GetVolume.code, GetBattery.code), transport.codes)
            transport.answer(GetBattery.answer(3_900))
            assertEquals(9, volume.await())
            assertEquals(3_900, battery.await())
        }

    @Test
    fun `an answer cut in pieces, after noise, is understood`() =
        runTest {
            val link = link()
            val volume = async { link.send(GetVolume) }
            runCurrent()
            transport.receive(byteArrayOf(9, 1, 9))
            for (byte in frame(volume(3).toBytes())) transport.receive(byteArrayOf(byte))
            assertEquals(3, volume.await())
        }

    @Test
    fun `a silent box does not block the next command`() =
        runTest {
            val link = link()
            assertFailsWith<LinkException.TimedOut> { link.send(GetVolume) }
            transport.answer(volume(1))
            val battery = async { link.send(GetBattery) }
            runCurrent()
            transport.answer(GetBattery.answer(4_000))
            assertEquals(4_000, battery.await())
        }

    @Test
    fun `a refusal and an answer without its values are told apart`() =
        runTest {
            val link = link()
            val refused = async { runCatching { link.send(GetState) } }
            runCurrent()
            transport.answer(Answer.Refused(GetState.code))
            assertIs<LinkException.Refused>(refused.await().exceptionOrNull())

            val unreadable = async { runCatching { link.send(GetState) } }
            runCurrent()
            transport.answer(Answer.Done(GetState.code))
            assertIs<LinkException.Unreadable>(unreadable.await().exceptionOrNull())
        }

    @Test
    fun `a posted order does not wait`() =
        runTest {
            val link = link()
            repeat(3) { link.post(Next) }
            assertEquals(3, transport.codes.size)
            assertEquals(0, testScheduler.currentTime)
        }

    @Test
    fun `a lost connection ends what waits and what comes`() =
        runTest {
            val link = link()
            val waiting = async { runCatching { link.send(PlayPause) } }
            runCurrent()
            assertTrue(link.isOpen.value)
            transport.fail()
            val failure = waiting.await().exceptionOrNull()
            assertIs<LinkException.Closed>(failure)
            assertFalse(link.isOpen.value)
            assertFailsWith<LinkException.Closed> { link.send(PlayPause) }
            assertEquals(0, testScheduler.currentTime)
        }

    @Test
    fun `a write that fails says the connection is closed`() =
        runTest {
            val link = link()
            transport.isBroken = true
            assertFailsWith<LinkException.Closed> { link.send(PlayPause) }
        }

    @Test
    fun `closing ends the link`() =
        runTest {
            val link = link()
            link.close()
            assertFalse(link.isOpen.value)
            assertFailsWith<LinkException.Closed> { link.post(Next) }
        }

    @Test
    fun `a caller that gives up leaves its turn`() =
        runTest {
            val link = link()
            val given = launch { link.send(GetBattery) }
            runCurrent()
            given.cancel()
            advanceTimeBy(1)
            val volume = async { link.send(GetVolume) }
            runCurrent()
            transport.answer(volume(5))
            assertEquals(5, volume.await())
        }
}
