package dev.androne.aurabox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import dev.androne.aurabox.drawing.DrawingActions
import dev.androne.aurabox.drawing.DrawingScreen
import dev.androne.aurabox.drawing.DrawingState
import dev.androne.aurabox.drawing.HEART
import dev.androne.aurabox.drawing.SUNSET
import dev.androne.aurabox.drawing.WAVE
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
import dev.androne.aurabox.settings.SettingsActions
import dev.androne.aurabox.settings.SettingsScreen
import dev.androne.aurabox.theme.AuraboxTheme
import dev.androne.aurabox.updates.Updates
import dev.androne.aurabox.updates.Version
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.ZoneId

private const val FRAME = 64L
private const val STAY = 24
private const val SWIPE = 7

private val BOX =
    HomeState.Connected(
        box =
            BoxState(
                isOn = true,
                volume = 72,
                isPlaying = true,
                view = View.RAINBOW,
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

/** Makes the pictures of the README, only when asked: see `docs/architecture.md`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReadmePicturesTest {
    @get:Rule
    val compose = createComposeRule()

    private val start =
        LocalDateTime
            .of(2026, 12, 26, 17, 42, 33)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli() + 120

    @Before
    fun onlyWhenAsked() = assumeTrue(System.getenv("README_PICTURES") != null)

    @Test
    @Config(sdk = [35], qualifiers = "w800dp-h360dp-land-160dpi")
    fun hero() {
        var state by mutableStateOf(BOX)
        var now by mutableLongStateOf(start)
        var frame = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            AuraboxTheme(state.accent, isDark = true) {
                HomeScreen(
                    state,
                    { now },
                    HomeActions(show = { state = state.copy(box = state.box.copy(view = it), picture = null) }),
                )
            }
        }

        fun next() {
            now += FRAME
            compose.mainClock.advanceTimeBy(FRAME)
            compose.onRoot().capture("readme/hero-%03d".format(frame++))
        }
        compose.mainClock.advanceTimeBy(2_000)
        repeat(3) {
            repeat(STAY) { next() }
            val screen = compose.onNode(hasContentDescription("Screen of the box", substring = true))
            screen.performTouchInput { down(center) }
            repeat(SWIPE) {
                screen.performTouchInput { moveBy(Offset(-width * 0.09f, 0f)) }
                next()
            }
            screen.performTouchInput { up() }
        }
        repeat(STAY) { next() }
        state = state.copy(picture = SUNSET)
        repeat(STAY) { next() }
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1840dp-h980dp-land-160dpi")
    fun screens() {
        compose.setContent {
            Row(
                modifier = Modifier.background(Color(0xFF23262E)).padding(32.dp),
                horizontalArrangement = Arrangement.spacedBy(42.dp),
            ) {
                val fire = BOX.copy(box = BOX.box.copy(view = View.FIRE))
                val drawing = DrawingState(SUNSET, listOf(SUNSET, WAVE, HEART), canUndo = true)
                Phone(fire) { HomeScreen(fire, { start }, HomeActions()) }
                Phone(BOX.copy(picture = SUNSET)) { DrawingScreen(drawing, DrawingActions()) }
                Phone(fire) { SettingsScreen(fire, Updates(), Version(0, 1, 0), { start }, SettingsActions()) }
                val clock = BOX.copy(box = BOX.box.copy(view = View.CLOCK))
                Phone(clock, isDark = false) { HomeScreen(clock, { start }, HomeActions()) }
            }
        }
        compose.onRoot().capture("readme/screens")
    }
}

@Composable
private fun Phone(
    state: HomeState,
    isDark: Boolean = true,
    content: @Composable () -> Unit,
) {
    Box(Modifier.size(412.dp, 915.dp).clip(RoundedCornerShape(36.dp))) {
        AuraboxTheme(state.accent, isDark, content)
    }
}
