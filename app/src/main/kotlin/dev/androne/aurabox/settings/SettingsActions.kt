package dev.androne.aurabox.settings

import dev.androne.aurabox.protocol.Alarm
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Sound
import dev.androne.aurabox.protocol.View

/** What a finger can do on the settings. */
data class SettingsActions(
    val close: () -> Unit = {},
    val show: (View) -> Unit = {},
    val openDrawing: () -> Unit = {},
    val setLamp: (LedColor) -> Unit = {},
    /** From 1 to [dev.androne.aurabox.protocol.SetBrightness.FULL]. */
    val setBrightness: (Int) -> Unit = {},
    val setSound: (Sound) -> Unit = {},
    val setAlarm: (Alarm) -> Unit = {},
    /** In minutes, 0 for never. */
    val setSleepTimer: (Int) -> Unit = {},
    val setFahrenheit: (Boolean) -> Unit = {},
    val setAutomatic: (Boolean) -> Unit = {},
    val check: () -> Unit = {},
    val openGuide: () -> Unit = {},
    val openDownload: () -> Unit = {},
    val openAuthor: () -> Unit = {},
)
