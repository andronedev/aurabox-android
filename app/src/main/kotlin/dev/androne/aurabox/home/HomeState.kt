package dev.androne.aurabox.home

import dev.androne.aurabox.link.screen.temperatureColor
import dev.androne.aurabox.protocol.Alarm
import dev.androne.aurabox.protocol.BoxState
import dev.androne.aurabox.protocol.FirmwareVersion
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Picture
import dev.androne.aurabox.protocol.View

/** Where the application is with the box. */
sealed interface HomeState {
    data object BluetoothOff : HomeState

    data object NotAllowed : HomeState

    data object NoBox : HomeState

    data object Searching : HomeState

    data object Connecting : HomeState

    /** Away, off, or taken by two other devices: from here they look the same. */
    data object Unreachable : HomeState

    data object OriginalFirmware : HomeState

    /** Also a box in standby, which hung up. */
    data class Connected(
        val box: BoxState,
        val isFahrenheit: Boolean = false,
        val isDemo: Boolean = false,
        /** Null when the box does not say it, as those below. */
        val alarm: Alarm? = null,
        /** Before standby, 0 for never. */
        val minutesLeft: Int? = null,
        /** Null before the firmware 1.1.0. */
        val version: FirmwareVersion? = null,
        /** What it shows in place of its view, if anything. */
        val picture: Picture? = null,
    ) : HomeState
}

/** What a finger can do on the home. */
data class HomeActions(
    val connect: () -> Unit = {},
    val turnOnBluetooth: () -> Unit = {},
    val allow: () -> Unit = {},
    val searchAnother: () -> Unit = {},
    val cancelSearch: () -> Unit = {},
    val retry: () -> Unit = {},
    val openGuide: () -> Unit = {},
    val tryDemo: () -> Unit = {},
    val leaveDemo: () -> Unit = {},
    val openSettings: () -> Unit = {},
    val setPower: (Boolean) -> Unit = {},
    val show: (View) -> Unit = {},
    val playPause: () -> Unit = {},
    val next: () -> Unit = {},
    val previous: () -> Unit = {},
    /** From 0 to [dev.androne.aurabox.protocol.SetVolume.STEPS]. */
    val setVolume: (Int) -> Unit = {},
)

/** The colour the application takes, white for none. */
val HomeState.accent: LedColor
    get() =
        when (this) {
            HomeState.BluetoothOff, HomeState.NotAllowed -> LedColor.WHITE
            is HomeState.Connected -> if (box.isOn) picture?.accent ?: box.accent else LedColor.WHITE
            else -> LedColor.BLUE
        }

/** The colour it has the most of. */
private val Picture.accent: LedColor
    get() = (LedColor.entries - LedColor.BLACK).maxBy(::count).takeIf { count(it) > 0 } ?: LedColor.WHITE

private val BoxState.accent: LedColor
    get() =
        when (view) {
            View.CLOCK, View.COUNTDOWN -> LedColor.CYAN
            View.TEMPERATURE -> celsius?.let(::temperatureColor) ?: LedColor.CYAN
            View.LAMP -> settings?.lamp ?: LedColor.CYAN
            View.MUSIC, View.FOREST -> LedColor.GREEN
            View.PARTY, View.SONG -> LedColor.MAGENTA
            View.PULSE -> LedColor.RED
            View.FIRE -> LedColor.YELLOW
            View.RAINBOW, View.RAIN -> LedColor.BLUE
            null -> LedColor.WHITE
        }
