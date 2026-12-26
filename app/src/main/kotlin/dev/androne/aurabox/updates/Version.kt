package dev.androne.aurabox.updates

import dev.androne.aurabox.protocol.FirmwareVersion

/** As in `v1.2.0-beta`. A [label] stands for a version that comes before the one without. */
data class Version(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val label: String? = null,
) : Comparable<Version> {
    override fun compareTo(other: Version): Int {
        val numbers = compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch })
        return when {
            numbers != 0 || label == other.label -> numbers
            label == null -> 1
            other.label == null -> -1
            else -> compareLabels(label, other.label)
        }
    }

    override fun toString() = "$major.$minor.$patch" + label?.let { "-$it" }.orEmpty()

    companion object {
        private val FORMAT = Regex("""v?(\d{1,6})\.(\d{1,6})(?:\.(\d{1,6}))?(?:-([0-9A-Za-z.-]+))?(?:\+.*)?""")

        /** Null for what is not a version. */
        fun read(tag: String): Version? {
            val (major, minor, patch, label) = FORMAT.matchEntire(tag.trim())?.destructured ?: return null
            return Version(major.toInt(), minor.toInt(), patch.toIntOrNull() ?: 0, label.ifEmpty { null })
        }

        /** Part by part, numbers as numbers: `beta.2` comes before `beta.10`. */
        private fun compareLabels(
            one: String,
            other: String,
        ): Int {
            val ones = one.split('.')
            val others = other.split('.')
            for ((a, b) in ones zip others) {
                val numbers = a.toIntOrNull() to b.toIntOrNull()
                val order =
                    when {
                        numbers.first != null && numbers.second != null -> compareValues(numbers.first, numbers.second)
                        numbers.first != null -> -1
                        numbers.second != null -> 1
                        else -> a.compareTo(b)
                    }
                if (order != 0) return order
            }
            return ones.size - others.size
        }
    }
}

/** A box that does not say its version has one from before 1.1.0: only 1.0.0-beta was published. */
internal fun FirmwareVersion?.toVersion() = if (this == null) Version(1, 0, 0) else Version(major, minor, patch)
