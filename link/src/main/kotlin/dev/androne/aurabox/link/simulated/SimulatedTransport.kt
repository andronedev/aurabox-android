package dev.androne.aurabox.link.simulated

import dev.androne.aurabox.link.Transport
import dev.androne.aurabox.protocol.FrameReader
import dev.androne.aurabox.protocol.frame
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.consumeAsFlow
import java.io.IOException

/** The longest command our firmware takes. */
private const val LONGEST_COMMAND = 96

/** A connection to a [SimulatedBox], which ends without an answer when the box goes to standby, as with a real one. */
class SimulatedTransport(
    private val box: SimulatedBox,
) : Transport {
    private val reader = FrameReader(LONGEST_COMMAND)
    private val standbys = box.standbys
    private val answers = Channel<ByteArray>(Channel.UNLIMITED)

    override val incoming = answers.consumeAsFlow()

    override suspend fun write(bytes: ByteArray) {
        for (message in reader.read(bytes)) {
            if (box.standbys != standbys) {
                close()
                throw IOException("Closed")
            }
            val answer = box.answer(message)
            if (box.standbys != standbys) return close()
            if (answers.trySend(frame(answer)).isFailure) throw IOException("Closed")
        }
    }

    override fun close() {
        answers.close()
    }
}
