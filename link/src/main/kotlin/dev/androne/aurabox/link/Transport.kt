package dev.androne.aurabox.link

import kotlinx.coroutines.flow.Flow

/** An open connection that carries bytes both ways, cut and joined as it likes. */
interface Transport {
    /** Collected once. Ends, normally or with an exception, when the connection does. */
    val incoming: Flow<ByteArray>

    /** Returns once all of [bytes] left. A cancellation must not cut a frame in the middle. */
    suspend fun write(bytes: ByteArray)

    fun close()
}
