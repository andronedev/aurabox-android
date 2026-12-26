package dev.androne.aurabox.updates

import org.json.JSONArray
import org.json.JSONException

/** A version published on GitHub. */
data class Release(
    val version: Version,
    /** What is new, as plain text. */
    val notes: String,
) {
    companion object {
        private const val LONGEST_NOTES = 10
        private val MARKS = Regex("""\*\*|__|`""")
        private val LINK = Regex("""!?\[([^]]*)]\([^)]*\)""")
        private val BULLET = Regex("""^\s*[-*+]\s+""")
        private val TITLE = Regex("""^#+\s*""")

        /** All of the [answer] of GitHub, betas included. Null when it makes no sense. */
        fun readAll(answer: String): List<Release>? =
            try {
                val releases = JSONArray(answer)
                (0 until releases.length())
                    .map(releases::getJSONObject)
                    .filterNot { it.optBoolean("draft") }
                    .mapNotNull { release ->
                        val notes = if (release.isNull("body")) "" else release.optString("body")
                        Version.read(release.getString("tag_name"))?.let { Release(it, plain(notes)) }
                    }
            } catch (_: JSONException) {
                null
            }

        /** The first lines of a Markdown text, without its marks nor its tables. */
        internal fun plain(markdown: String): String =
            markdown
                .lines()
                .filterNot { it.isBlank() || it.trimStart().startsWith("|") }
                .take(LONGEST_NOTES)
                .joinToString("\n") { line ->
                    line
                        .replace(LINK, "$1")
                        .replace(MARKS, "")
                        .replace(TITLE, "")
                        .replace(BULLET, "• ")
                        .trim()
                }
    }
}
