package dev.androne.aurabox.updates

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val TIMEOUT = 10_000

/** Where the versions are published. */
enum class Project(
    internal val repository: String,
) {
    FIRMWARE("aurabox-firmware"),
    APPLICATION("aurabox-android"),
}

fun interface ReleaseSource {
    /** The list of the releases as GitHub gives it, or null: offline, or a project that is not public. */
    suspend fun read(project: Project): String?
}

/** Says nothing of who asks. Without a name of its own, a request would give the model of the phone. */
object GitHub : ReleaseSource {
    override suspend fun read(project: Project): String? =
        withContext(Dispatchers.IO) {
            try {
                val url = URL("https://api.github.com/repos/andronedev/${project.repository}/releases?per_page=20")
                val connection = url.openConnection() as HttpURLConnection
                try {
                    connection.connectTimeout = TIMEOUT
                    connection.readTimeout = TIMEOUT
                    connection.setRequestProperty("User-Agent", "Aurabox")
                    connection.setRequestProperty("Accept", "application/vnd.github+json")
                    if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
                    connection.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    connection.disconnect()
                }
            } catch (_: IOException) {
                null
            }
        }
}

/** What stays between two launches. */
interface UpdatesMemory {
    /** Whether to look every day. */
    var isAutomatic: Boolean

    /** When it last looked, in milliseconds, 0 for never. */
    var lastCheck: Long

    /** The last list GitHub gave. */
    operator fun get(project: Project): Release?

    operator fun set(
        project: Project,
        release: Release,
    )
}

class PreferencesUpdatesMemory(
    context: Context,
) : UpdatesMemory {
    private val preferences = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    override var isAutomatic: Boolean
        get() = preferences.getBoolean(AUTOMATIC, true)
        set(value) = preferences.edit { putBoolean(AUTOMATIC, value) }

    override var lastCheck: Long
        get() = preferences.getLong("lastCheck", 0)
        set(value) = preferences.edit { putLong("lastCheck", value) }

    override fun get(project: Project): Release? {
        val version = preferences.getString("${project.name}.version", null)?.let(Version::read) ?: return null
        return Release(version, preferences.getString("${project.name}.notes", null).orEmpty())
    }

    override fun set(
        project: Project,
        release: Release,
    ) = preferences.edit {
        putString("${project.name}.version", release.version.toString())
        putString("${project.name}.notes", release.notes)
    }

    internal companion object {
        const val NAME = "updates"
        const val AUTOMATIC = "automatic"
    }
}
