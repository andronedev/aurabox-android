package dev.androne.aurabox.bluetooth

import dev.androne.aurabox.link.Transport
import kotlinx.coroutines.flow.Flow
import java.io.IOException

/** What the phone knows of the boxes around, each named by its address. */
interface Bluetooth {
    /** Starts with what is true now. */
    val isOn: Flow<Boolean>

    /** Whether the user lets the application use it. */
    val isAllowed: Boolean

    /** The boxes this phone is paired with. */
    fun pairedBoxes(): List<String>

    fun isPaired(address: String): Boolean

    /**
     * Connects, and pairs first when needed.
     *
     * @throws IOException when the box does not answer.
     */
    suspend fun open(address: String): Transport
}

/** The box to go back to. */
interface BoxMemory {
    var address: String?
}
