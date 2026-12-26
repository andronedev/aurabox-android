package dev.androne.aurabox.settings

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import dev.androne.aurabox.capture
import dev.androne.aurabox.home.HomeActions
import dev.androne.aurabox.home.HomeScreen
import dev.androne.aurabox.home.HomeState
import dev.androne.aurabox.home.accent
import dev.androne.aurabox.protocol.Alarm
import dev.androne.aurabox.protocol.BoxState
import dev.androne.aurabox.protocol.FirmwareVersion
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Sound
import dev.androne.aurabox.protocol.View
import dev.androne.aurabox.theme.AuraboxTheme
import dev.androne.aurabox.updates.Release
import dev.androne.aurabox.updates.Updates
import dev.androne.aurabox.updates.Version
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

private val BOX =
    HomeState.Connected(
        box =
            BoxState(
                isOn = true,
                volume = 72,
                isPlaying = true,
                view = View.FIRE,
                battery = 5,
                isPlugged = false,
                celsius = 21,
                devices = 1,
                isPairing = false,
                settings = BoxState.Settings(5, LedColor.MAGENTA, Sound.BASS_BOOST, has12Hours = false),
            ),
        alarm = Alarm(7, 30, isOn = true),
        minutesLeft = 23,
        version = FirmwareVersion(1, 1, 0, hasCalls = false),
    )

/** From 1.0.0-beta, which says little. */
private val OLD_BOX =
    BOX.copy(box = BOX.box.copy(settings = null, view = View.LAMP), alarm = null, minutesLeft = null, version = null)

private val NOTES =
    """
    - AAC and SBC, a tone corrected from measurements, bass boost
    - Views that follow the music and its beat, the time and the title of the song
    - An open protocol
    """.trimIndent()

private val NEWS = Updates(firmware = Release(Version(1, 2, 0), Release.plain(NOTES)))

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "fr-w412dp-h915dp-420dpi")
class SettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf<HomeState>(BOX)
    private var updates by mutableStateOf(Updates())
    private var isDark by mutableStateOf(true)
    private var fontScale by mutableStateOf(1f)
    private var isHome by mutableStateOf(false)
    private val done = mutableListOf<Any>()

    private val now =
        LocalDateTime
            .of(2026, 12, 26, 17, 42, 33)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli() + 120

    private val actions =
        SettingsActions(
            show = done::add,
            setLamp = done::add,
            setBrightness = done::add,
            setSound = done::add,
            setAlarm = done::add,
            setSleepTimer = done::add,
            setFahrenheit = done::add,
        )

    private fun start() =
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                AuraboxTheme(state.accent, isDark) {
                    if (isHome) {
                        HomeScreen(state, { now }, HomeActions(), hasNews = true)
                    } else {
                        SettingsScreen(state, updates, Version(0, 1, 0), { now }, actions)
                    }
                }
            }
        }

    private fun capture(name: String) = compose.onRoot().capture("settings-$name")

    private fun scrollDown() = repeat(4) { compose.onNode(hasScrollAction()).performTouchInput { swipeUp() } }

    @Test
    fun `what is touched is asked`() {
        start()
        compose.onNodeWithContentDescription("Pluie").performClick()
        compose.onNodeWithContentDescription("Cyan").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Luminosité").performScrollTo().performTouchInput {
            down(centerLeft)
            repeat(10) { moveBy(Offset(width / 10f, 0f)) }
            up()
        }
        compose.onNodeWithText("Normal").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Réveil").performScrollTo().performClick()
        compose.onNodeWithText("60").performScrollTo().performClick()
        compose.onNodeWithText("°F").performScrollTo().performClick()
        val brightness = done.filterIsInstance<Int>().dropLast(1)
        assertEquals(7, brightness.last())
        val others = listOf(View.RAIN, LedColor.CYAN, Sound.NORMAL, Alarm(7, 30, isOn = false), 60, true)
        assertEquals(others, done - brightness.toSet())
    }

    @Test
    fun `an alarm chosen is on`() {
        state = BOX.copy(alarm = Alarm(6, 5, isOn = false))
        start()
        compose.onNodeWithText("06:05").performScrollTo().performClick()
        compose.onNode(isDialog()).capture("settings-alarm")
        compose.onNodeWithText("OK").performClick()
        assertEquals<List<Any>>(listOf(Alarm(6, 5, isOn = true)), done)
    }

    @Test
    fun `the settings, in the light and in the dark`() {
        start()
        for (theme in listOf("dark", "light")) {
            isDark = theme == "dark"
            capture(theme)
        }
        scrollDown()
        capture("end-light")
        isDark = true
        capture("end-dark")
        state = OLD_BOX
        capture("old-end")
    }

    @Test
    fun `an update to install`() {
        updates = NEWS
        state = BOX.copy(box = BOX.box.copy(view = View.CLOCK))
        isHome = true
        start()
        compose.onRoot().capture("settings-news-home")
        isHome = false
        capture("news")
        compose.onNodeWithText("Firmware 1.2.0").performClick()
        capture("news-open")
        isDark = false
        capture("news-open-light")
    }

    @Test
    fun `little to say`() {
        state = OLD_BOX
        start()
        capture("old")
        state = HomeState.NoBox
        updates = Updates(check = Updates.Check.NO_ANSWER)
        capture("no-box")
        updates = Updates(check = Updates.Check.DONE)
        isDark = false
        capture("no-box-light")
    }

    @Test
    @Config(qualifiers = "+w320dp-h480dp-320dpi")
    fun `a small phone, then with large text`() {
        isHome = true
        state = BOX.copy(isDemo = true)
        start()
        compose.onRoot().capture("settings-small-home")
        isHome = false
        capture("small")
        fontScale = 2f
        scrollDown()
        capture("small-large-text-end")
        compose.onNodeWithText("Normal").performScrollTo()
        capture("small-large-text")
        compose.onNodeWithText("07:30").performScrollTo().performClick()
        compose.onNode(isDialog()).capture("settings-small-alarm")
    }

    @Test
    @Config(qualifiers = "+w800dp-h360dp-land-420dpi")
    fun `a phone that lies`() {
        start()
        capture("lying")
    }
}
