package dev.androne.aurabox.drawing

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import dev.androne.aurabox.R
import dev.androne.aurabox.capture
import dev.androne.aurabox.home.HomeActions
import dev.androne.aurabox.home.HomeScreen
import dev.androne.aurabox.home.HomeState
import dev.androne.aurabox.home.accent
import dev.androne.aurabox.protocol.BoxState
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Picture
import dev.androne.aurabox.protocol.Sound
import dev.androne.aurabox.protocol.View
import dev.androne.aurabox.settings.SettingsActions
import dev.androne.aurabox.settings.SettingsScreen
import dev.androne.aurabox.theme.AuraboxTheme
import dev.androne.aurabox.updates.Updates
import dev.androne.aurabox.updates.Version
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val DRAWN = DrawingState(SUNSET, listOf(SUNSET, WAVE, HEART), canUndo = true)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "fr-w412dp-h915dp-420dpi")
class DrawingCapturesTest {
    @get:Rule
    val compose = createComposeRule()

    private enum class Shown { DRAWING, SETTINGS, HOME }

    private var shown by mutableStateOf(Shown.DRAWING)
    private var state by mutableStateOf(DRAWN)
    private var isDark by mutableStateOf(true)
    private var fontScale by mutableStateOf(1f)

    private val box
        get() =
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
                        settings = BoxState.Settings(5, LedColor.MAGENTA, Sound.NORMAL, has12Hours = false),
                    ),
                picture = state.picture.takeIf { it != Picture.BLACK },
            )

    private fun start() =
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                AuraboxTheme(box.accent, isDark) {
                    when (shown) {
                        Shown.DRAWING -> {
                            DrawingScreen(state, DrawingActions())
                        }

                        Shown.HOME -> {
                            HomeScreen(box, { 0L }, HomeActions())
                        }

                        Shown.SETTINGS -> {
                            SettingsScreen(box, Updates(), Version(0, 1, 0), { 0L }, SettingsActions())
                        }
                    }
                }
            }
        }

    private fun capture(name: String) = compose.onRoot().capture("drawing-$name")

    @Test
    fun `the drawing, from nothing to the home`() {
        start()
        for (theme in listOf("dark", "light")) {
            isDark = theme == "dark"
            capture(theme)
        }
        state = DRAWN.copy(picture = WAVE.with(8, 1, LedColor.WHITE))
        capture("not-kept-light")
        isDark = true
        capture("not-kept")
        state = DrawingState(Picture.BLACK, emptyList())
        capture("empty")
        shown = Shown.SETTINGS
        capture("settings-empty")
        state = DRAWN
        capture("settings")
        shown = Shown.HOME
        capture("home")
    }

    @Test
    @Config(qualifiers = "+w320dp-h480dp-320dpi")
    fun `a small phone, then with large text`() {
        start()
        capture("small")
        fontScale = 2f
        capture("small-large-text")
    }

    @Test
    @Config(qualifiers = "+w800dp-h360dp-land-420dpi")
    fun `a phone that lies`() {
        start()
        capture("lying")
    }

    @Test
    fun `the icon`() {
        val icon = RuntimeEnvironment.getApplication().getDrawable(R.mipmap.ic_launcher)!!
        compose.setContent {
            Row(Modifier.background(Color(0xFF6F7580)).padding(24.dp), Arrangement.spacedBy(24.dp)) {
                for (side in listOf(160, 64, 40)) {
                    Image(
                        icon.toBitmap(480, 480).asImageBitmap(),
                        contentDescription = null,
                        Modifier.size(side.dp).clip(CircleShape),
                    )
                }
            }
        }
        compose.onRoot().capture("icon")
    }
}
