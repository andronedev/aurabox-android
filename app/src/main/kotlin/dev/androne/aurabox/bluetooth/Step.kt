package dev.androne.aurabox.bluetooth

/** What the user asked for, kept while Android asks for its agreements. */
enum class Step {
    /** Connects to a paired box, or searches for one. */
    CONNECT,

    /** Searches for another box. */
    SEARCH,

    TURN_ON,

    /** Asks again for a permission that was refused. */
    ALLOW,
}
