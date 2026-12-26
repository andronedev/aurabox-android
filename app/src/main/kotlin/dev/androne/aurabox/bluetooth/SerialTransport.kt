package dev.androne.aurabox.bluetooth

import dev.androne.aurabox.link.Transport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlin.time.Duration

private const val LONGEST_READ = 1_024

/** What is needed of a Bluetooth socket. Its calls block until [close], from any thread, ends them. */
interface SerialSocket {
    val input: InputStream
    val output: OutputStream

    fun connect()

    fun close()
}

class SerialTransport(
    private val socket: SerialSocket,
) : Transport {
    override val incoming =
        flow {
            val buffer = ByteArray(LONGEST_READ)
            while (true) {
                val length = socket.input.read(buffer)
                if (length < 0) break
                emit(buffer.copyOf(length))
            }
        }.flowOn(Dispatchers.IO)

    override suspend fun write(bytes: ByteArray) =
        withContext(Dispatchers.IO + NonCancellable) {
            socket.output.write(bytes)
            socket.output.flush()
        }

    override fun close() = socket.close()
}

/**
 * Leaves nothing open when it fails or is cancelled.
 *
 * @throws IOException when there is no connection after [timeout].
 */
suspend fun SerialSocket.open(timeout: Duration): Transport {
    try {
        coroutineScope {
            val connection = async(Dispatchers.IO) { runCatching { connect() } }
            try {
                withTimeout(timeout) { connection.await() }.getOrThrow()
            } catch (failure: Throwable) {
                close()
                throw failure
            }
        }
    } catch (late: TimeoutCancellationException) {
        throw IOException("No answer", late)
    } catch (failure: Throwable) {
        close()
        throw failure
    }
    return SerialTransport(this)
}
