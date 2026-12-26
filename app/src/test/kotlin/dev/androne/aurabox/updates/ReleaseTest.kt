package dev.androne.aurabox.updates

import dev.androne.aurabox.protocol.FirmwareVersion
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Android itself reads the JSON. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReleaseTest {
    private fun version(tag: String) = checkNotNull(Version.read(tag)) { tag }

    @Test
    fun `versions are in order`() {
        val tags = "v1.0.0-alpha v1.0.0-beta v1.0.0-beta.2 v1.0.0-beta.10 v1.0.0-rc.1 v1.0.0 1.0.1 v1.2 v1.10.0 v2.0.0"
        val versions = tags.split(' ').map(::version)
        assertEquals(versions, versions.shuffled().sorted())
        assertEquals("1.0.0-beta.2", "${versions[2]}")
        for (tag in listOf("", "latest", "v1", "1.2.3.4", "99999999999.0.0")) assertNull(Version.read(tag), tag)
    }

    @Test
    fun `an old box has everything after 1_0_0 to install`() {
        val old = null.toVersion()
        assertTrue(version("v1.0.0-beta") < old)
        assertTrue(version("v1.1.0-beta") > old)
        val box = FirmwareVersion(1, 1, 0, hasCalls = true).toVersion()
        assertTrue(version("v1.1.0") <= box)
        assertTrue(version("v1.1.1-beta") > box)
    }

    @Test
    fun `the answer of GitHub`() {
        val releases =
            Release.readAll(
                """[
                {"tag_name": "nightly", "draft": false, "body": ""},
                {"tag_name": "v3.0.0", "draft": true, "body": "Not yet"},
                {"tag_name": "v1.2.0-beta", "prerelease": true, "body": "## New\r\n\r\n- **AAC**, see [it](https://a.b/c)"},
                {"tag_name": "v1.1.0", "body": null}
                ]""",
            )
        val beta = Release(version("1.2.0-beta"), "New\n• AAC, see it")
        assertEquals(listOf(beta, Release(version("1.1.0"), "")), releases)
        assertEquals(emptyList(), Release.readAll("[]"))
        assertNull(Release.readAll("""{"message": "Not Found"}"""))
        assertNull(Release.readAll("<html>"))
    }

    @Test
    fun `long notes are cut and tables left out`() {
        val notes = Release.plain("| a | b |\n|---|---|\n" + List(30) { "* line $it" }.joinToString("\n\n"))
        assertEquals("• line 0", notes.lines().first())
        assertEquals(10, notes.lines().size)
    }
}
