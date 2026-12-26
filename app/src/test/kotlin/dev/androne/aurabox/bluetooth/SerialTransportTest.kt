package dev.androne.aurabox.bluetooth

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** In real time: what matters here is that blocking calls are let go. */
class SerialTransportTest {
    private class FakeSocket(
        private val answers: Boolean = true,
    ) : SerialSocket {
        val box = PipedOutputStream()
        override val input = PipedInputStream(box)
        override val output = ByteArrayOutputStream()
        val isCalled = CompletableDeferred<Unit>()
        private val closed = CountDownLatch(1)
        val isClosed get() = closed.count == 0L

        override fun connect() {
            isCalled.complete(Unit)
            if (answers) return
            closed.await()
            throw IOException("Closed while connecting")
        }

        override fun close() {
            closed.countDown()
            box.close()
        }
    }

    @Test
    fun `bytes go both ways until the box hangs up`() =
        runBlocking {
            val socket = FakeSocket()
            val transport = socket.open(5.seconds)
            transport.write(byteArrayOf(1, 2, 3))
            assertContentEquals(byteArrayOf(1, 2, 3), socket.output.toByteArray())
            val received = async { transport.incoming.toList().flatMap { it.toList() } }
            socket.box.write(byteArrayOf(4, 5))
            socket.box.flush()
            transport.close()
            assertEquals(listOf<Byte>(4, 5), received.await())
        }

    @Test
    fun `a box that does not answer is given up`() =
        runBlocking {
            val socket = FakeSocket(answers = false)
            assertFailsWith<IOException> { socket.open(50.milliseconds) }
            assertTrue(socket.isClosed)
        }

    @Test
    fun `a call that is cancelled leaves nothing open`() =
        runBlocking {
            val socket = FakeSocket(answers = false)
            val call = launch { socket.open(30.seconds) }
            socket.isCalled.await()
            call.cancelAndJoin()
            assertTrue(socket.isClosed)
        }
}
