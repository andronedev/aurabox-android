package dev.androne.aurabox.home

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.androne.aurabox.capture
import dev.androne.aurabox.protocol.BoxState
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Sound
import dev.androne.aurabox.protocol.View
import dev.androne.aurabox.theme.AuraboxTheme
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test

private val BOX =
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
        settings = BoxState.Settings(7, LedColor.MAGENTA, Sound.NORMAL, has12Hours = false),
    )

/** The home in all its states, each left as a picture. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-420dpi")
class HomeCapturesTest {
    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf<HomeState>(HomeState.Connecting)
    private var isDark by mutableStateOf(false)
    private var fontScale by mutableStateOf(1f)

    private val now =
        LocalDateTime
            .of(2026, 12, 26, 17, 42, 33)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli() + 120

    private fun start() =
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                AuraboxTheme(state.accent, isDark) { HomeScreen(state, { now }, HomeActions()) }
            }
        }

    private fun capture(
        name: String,
        state: HomeState,
        isDark: Boolean = true,
    ) {
        this.state = state
        this.isDark = isDark
        compose.onRoot().capture(name)
    }

    @Test
    fun `every view, in the light and in the dark`() {
        start()
        for (view in View.entries) {
            val state = HomeState.Connected(BOX.copy(view = view), isDemo = true)
            capture("view-${view.name.lowercase()}-dark", state)
            capture("view-${view.name.lowercase()}-light", state, isDark = false)
        }
    }

    @Test
    fun `a finger between two views`() {
        start()
        state = HomeState.Connected(BOX.copy(view = View.FIRE), isDemo = true)
        isDark = true
        compose.onNodeWithContentDescription("Screen of the box: Fire").performTouchInput {
            down(center)
            repeat(8) { moveBy(Offset(-width / 24f, 0f)) }
        }
        compose.onRoot().capture("swipe-dark")
    }

    @Test
    @Config(qualifiers = "+fr")
    fun `what goes wrong, in French`() {
        start()
        for (isDark in listOf(true, false)) {
            val theme = if (isDark) "dark" else "light"
            capture("bluetooth-off-$theme", HomeState.BluetoothOff, isDark)
            capture("no-box-$theme", HomeState.NoBox, isDark)
            capture("connecting-$theme", HomeState.Connecting, isDark)
            capture("not-allowed-$theme", HomeState.NotAllowed, isDark)
            capture("searching-$theme", HomeState.Searching, isDark)
            capture("unreachable-$theme", HomeState.Unreachable, isDark)
            capture("original-firmware-$theme", HomeState.OriginalFirmware, isDark)
            capture("demo-$theme", HomeState.Connected(BOX.copy(view = View.CLOCK), isDemo = true), isDark)
            capture("standby-$theme", HomeState.Connected(BOX.copy(isOn = false, isPlaying = false)), isDark)
            val old = BOX.copy(celsius = null, settings = null, isPlaying = false, view = View.TEMPERATURE)
            capture("unknown-$theme", HomeState.Connected(old.copy(battery = 0, volume = 0)), isDark)
            capture(
                "plugged-$theme",
                HomeState.Connected(BOX.copy(isPlugged = true, battery = 2, volume = 127)),
                isDark,
            )
        }
    }

    @Test
    @Config(qualifiers = "+fr-w320dp-h480dp-320dpi")
    fun `a small phone, then with large text`() {
        start()
        capture("small-dark", HomeState.Connected(BOX, isDemo = true))
        compose.onNodeWithContentDescription("Volume").assertIsDisplayed()
        capture("small-light", HomeState.Connected(BOX.copy(view = View.TEMPERATURE), isDemo = true), isDark = false)
        capture("small-unreachable", HomeState.Unreachable)
        capture("small-no-box", HomeState.NoBox, isDark = false)
        fontScale = 2f
        capture("small-large-text", HomeState.Connected(BOX.copy(view = View.TEMPERATURE, battery = 1), isDemo = true))
        capture("small-large-text-no-box", HomeState.NoBox)
        capture("small-large-text-unreachable", HomeState.Unreachable)
        compose.onNodeWithContentDescription("Volume").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "+w480dp-h1040dp-420dpi")
    fun `a large phone`() {
        start()
        capture("large-light", HomeState.Connected(BOX.copy(view = View.MUSIC), isDemo = true), isDark = false)
        capture("large-dark", HomeState.Connected(BOX.copy(view = View.CLOCK, isPlaying = false), isDemo = true))
        fontScale = 2f
        capture("large-large-text", HomeState.Connected(BOX.copy(view = View.PULSE), isDemo = true))
    }

    @Test
    @Config(qualifiers = "+w800dp-h360dp-land-420dpi")
    fun `a phone that lies`() {
        start()
        capture("lying-dark", HomeState.Connected(BOX.copy(view = View.RAINBOW), isDemo = true))
        capture("lying-light", HomeState.NoBox, isDark = false)
        capture("lying-unreachable", HomeState.Unreachable)
    }
}
