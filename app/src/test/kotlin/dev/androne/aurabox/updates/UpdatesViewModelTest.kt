package dev.androne.aurabox.updates

import dev.androne.aurabox.home.HomeState
import dev.androne.aurabox.protocol.BoxState
import dev.androne.aurabox.protocol.FirmwareVersion
import dev.androne.aurabox.settings.news
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val HOUR = 3_600_000L

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UpdatesViewModelTest {
    private class FakeMemory : UpdatesMemory {
        private val releases = mutableMapOf<Project, Release>()
        override var isAutomatic = true
        override var lastCheck = 0L

        override fun get(project: Project) = releases[project]

        override fun set(
            project: Project,
            release: Release,
        ) = releases.set(project, release)
    }

    private val dispatcher = StandardTestDispatcher()
    private val memory = FakeMemory()
    private val asked = mutableListOf<Project>()
    private var now = 1_000 * HOUR

    /** Null as for a private project or a phone that is offline. */
    private var answers = mapOf<Project, String>()

    private fun model() = UpdatesViewModel({ answers[it.also(asked::add)] }, memory) { now }

    private fun answer(tag: String) = """[{"tag_name": "$tag", "body": "New"}]"""

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `it looks once a day, answered or not`() =
        runTest(dispatcher) {
            val model = model()
            model.checkDaily()
            runCurrent()
            assertEquals<List<Project>>(Project.entries, asked)
            assertEquals(Updates(), model.state.value, "silent without an answer")

            now += 23 * HOUR
            model.checkDaily()
            runCurrent()
            assertEquals(2, asked.size)

            now += HOUR
            model.setAutomatic(false)
            runCurrent()
            assertEquals(2, asked.size)
            model.setAutomatic(true)
            runCurrent()
            assertEquals(4, asked.size)
        }

    @Test
    fun `asked for, it answers, and keeps what it knew`() =
        runTest(dispatcher) {
            answers = mapOf(Project.FIRMWARE to answer("v1.2.0"), Project.APPLICATION to "[]")
            val model = model()
            model.check()
            model.check()
            runCurrent()
            assertEquals(2, asked.size)
            assertEquals(Updates.Check.DONE, model.state.value.check)

            answers = emptyMap()
            model.check()
            runCurrent()
            assertEquals(Updates.Check.NO_ANSWER, model.state.value.check)
            assertEquals(
                Version(1, 2, 0),
                model.state.value.firmware
                    ?.version,
            )
            assertEquals(
                Version(1, 2, 0),
                model()
                    .state.value.firmware
                    ?.version,
            )
        }

    @Test
    fun `only what is newer and there is news`() {
        val updates = Updates(firmware = Release(Version(1, 2, 0), ""), application = Release(Version(0, 1, 0), ""))
        val here = Version(0, 1, 0)
        val state = BoxState(true, 0, false, null, 5, false, null, 1, false, null)
        val old = HomeState.Connected(state)
        assertNull(updates.news(old, here).application)
        assertEquals(updates.firmware, updates.news(old, here).firmware)
        assertTrue(updates.news(null, here).isEmpty)
        assertTrue(updates.news(old.copy(isDemo = true), here).isEmpty)
        assertTrue(updates.news(old.copy(version = FirmwareVersion(1, 2, 0, false)), here).isEmpty)
        assertFalse(updates.news(old.copy(version = FirmwareVersion(1, 1, 9, false)), here).isEmpty)
    }
}
