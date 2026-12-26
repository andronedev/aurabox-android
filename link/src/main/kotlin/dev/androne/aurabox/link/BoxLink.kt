package dev.androne.aurabox.link

import dev.androne.aurabox.protocol.Answer
import dev.androne.aurabox.protocol.Command
import dev.androne.aurabox.protocol.FrameReader
import dev.androne.aurabox.protocol.Order
import dev.androne.aurabox.protocol.frame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Why a command did not get its answer. */
sealed class LinkException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    /** The box does not know this command, or not with these values. */
    class Refused(
        command: Command<*>,
    ) : LinkException("$command was refused")

    class TimedOut(
        command: Command<*>,
    ) : LinkException("$command had no answer")

    class Unreadable(
        command: Command<*>,
    ) : LinkException("$command had an answer that makes no sense")

    class Closed(
        cause: Throwable? = null,
    ) : LinkException("The connection is closed", cause)
}

/**
 * Speaks to the box over [transport], one command at a time, in the order they are asked. Works as
 * long as [scope] does.
 */
class BoxLink(
    private val transport: Transport,
    scope: CoroutineScope,
    private val timeout: Duration = 2.seconds,
) {
    private class Pending(
        val code: Int,
    ) {
        val answer = CompletableDeferred<Answer>()
    }

    private val turn = Mutex()

    @Volatile
    private var pending: Pending? = null

    private val mutableIsOpen = MutableStateFlow(true)

    /** Never opens again: a new connection takes a new link. */
    val isOpen: StateFlow<Boolean> = mutableIsOpen.asStateFlow()

    init {
        scope.launch { listen() }.invokeOnCompletion { end(it) }
    }

    /**
     * Waits for its turn, then for the answer.
     *
     * @throws LinkException when there is none to give.
     */
    suspend fun <T> send(command: Command<T>): T =
        turn.withLock {
            val pending = Pending(command.code)
            this.pending = pending
            val answer =
                try {
                    withTimeoutOrNull(timeout) {
                        write(command)
                        pending.answer.await()
                    }
                } finally {
                    this.pending = null
                }
            when (answer) {
                null -> throw LinkException.TimedOut(command)
                is Answer.Refused -> throw LinkException.Refused(command)
                is Answer.Done -> command.readAnswer(answer.values) ?: throw LinkException.Unreadable(command)
            }
        }

    /** Sends without waiting for the answer, which is ignored: for pictures drawn live. */
    suspend fun post(order: Order) = turn.withLock { write(order) }

    fun close() {
        transport.close()
        end(null)
    }

    private suspend fun write(command: Command<*>) {
        if (!isOpen.value) throw LinkException.Closed()
        try {
            transport.write(frame(command.toBytes()))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            throw LinkException.Closed(failure)
        }
    }

    private suspend fun listen() {
        val reader = FrameReader()
        try {
            transport.incoming.collect { chunk -> reader.read(chunk).mapNotNull(Answer::read).forEach(::deliver) }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            end(failure)
        }
    }

    /** An answer nobody waits for came too late, or to a posted order. */
    private fun deliver(answer: Answer) {
        pending?.takeIf { it.code == answer.code }?.answer?.complete(answer)
    }

    private fun end(cause: Throwable?) {
        mutableIsOpen.value = false
        pending?.answer?.completeExceptionally(LinkException.Closed(cause))
    }
}
