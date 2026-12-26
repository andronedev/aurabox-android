package dev.androne.aurabox.settings

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.androne.aurabox.R
import dev.androne.aurabox.home.HomeState
import dev.androne.aurabox.home.SWIPED_VIEWS
import dev.androne.aurabox.home.shownView
import dev.androne.aurabox.home.timeAt
import dev.androne.aurabox.home.title
import dev.androne.aurabox.led.LedScreen
import dev.androne.aurabox.link.screen.draw
import dev.androne.aurabox.link.screen.scenery
import dev.androne.aurabox.protocol.Alarm
import dev.androne.aurabox.protocol.Picture
import dev.androne.aurabox.protocol.Sound
import dev.androne.aurabox.protocol.View
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private const val COLUMNS = 4

/** The moment the views that wait are drawn at, one where each is easy to know. */
private const val STILL = 1_260L

/** In minutes. The box has the same in its menu, and 20. */
private val SLEEPS = listOf(0, 10, 30, 60, 90)

private val FIRST_ALARM = Alarm(7, 0, isOn = false)

/** All that is set on the box itself. */
@Composable
internal fun BoxSettings(
    state: HomeState.Connected,
    now: () -> Long,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
) {
    val settings = state.box.settings
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        ViewGrid(state, now, actions.show, actions.openDrawing)
        SettingCard(stringResource(R.string.view_lamp)) { LedColors(settings?.lamp, actions.setLamp) }
        SettingCard(stringResource(R.string.brightness)) { Brightness(settings?.brightness, actions.setBrightness) }
        SettingRow(stringResource(R.string.sound)) {
            Choices(
                choices = listOf(Sound.NORMAL, Sound.BASS_BOOST),
                chosen = settings?.sound,
                label = { stringResource(if (it == Sound.NORMAL) R.string.sound_normal else R.string.sound_bass) },
                onChoose = actions.setSound,
                modifier = Modifier.width(196.dp),
            )
        }
        AlarmRow(state.alarm, settings?.has12Hours, actions.setAlarm)
        SettingCard(
            title = stringResource(R.string.sleep_timer),
            value = state.minutesLeft?.takeIf { it > 0 }?.let { stringResource(R.string.minutes, it) },
        ) {
            Choices(
                choices = SLEEPS,
                chosen = state.minutesLeft?.let { left -> SLEEPS.firstOrNull { it >= left } ?: SLEEPS.last() },
                label = { if (it == 0) stringResource(R.string.never) else "$it" },
                onChoose = actions.setSleepTimer,
            )
        }
        SettingRow(stringResource(R.string.view_temperature)) {
            Choices(
                choices = listOf(false, true),
                chosen = state.isFahrenheit,
                label = { if (it) "°F" else "°C" },
                onChoose = actions.setFahrenheit,
                modifier = Modifier.width(144.dp),
            )
        }
    }
}

/** Every view as the box shows it, and what is drawn by hand. Only the one it shows now moves. */
@Composable
private fun ViewGrid(
    state: HomeState.Connected,
    now: () -> Long,
    onShow: (View) -> Unit,
    onDraw: () -> Unit,
) {
    Column(Modifier.padding(vertical = 8.dp), Arrangement.spacedBy(4.dp)) {
        for (views in SWIPED_VIEWS.chunked(COLUMNS)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (view in views) {
                    ViewChoice(state, view, now, onClick = { onShow(view) }, Modifier.weight(1f))
                }
                if (views.size < COLUMNS) DrawingChoice(state.picture, onDraw, Modifier.weight(1f))
            }
        }
    }
}

/** A place to draw, which shows the drawing once the box does. */
@Composable
private fun DrawingChoice(
    picture: Picture?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = stringResource(R.string.drawing)
    val place =
        modifier
            .screenChoice(isShown = picture != null, onClick = onClick)
            .semantics { contentDescription = name }
            .padding(6.dp)
    if (picture != null) {
        LedScreen({ picture }, place, isShining = false)
    } else {
        val colors = MaterialTheme.colorScheme
        Box(
            modifier = place.aspectRatio(1f).background(colors.secondaryContainer, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_draw), contentDescription = null, tint = colors.onSecondaryContainer)
        }
    }
}

@Composable
private fun ViewChoice(
    state: HomeState.Connected,
    view: View,
    now: () -> Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isShown = state.shownView == view
    val name = stringResource(view.title)
    val shown = if (isShown) state.box else state.box.copy(isPlaying = true)
    LedScreen(
        picture = {
            val at = now()
            val moment = if (isShown) at else STILL
            draw(view, shown.scenery(timeAt(at), moment, state.isFahrenheit), moment)
        },
        modifier =
            modifier
                .screenChoice(isShown, onClick)
                .semantics { contentDescription = name }
                .padding(6.dp),
        isShining = false,
    )
}

/** A time to touch, which rings every day once chosen. */
@Composable
private fun AlarmRow(
    alarm: Alarm?,
    has12Hours: Boolean?,
    onSet: (Alarm) -> Unit,
) {
    val context = LocalContext.current
    val is24Hours = remember(has12Hours) { has12Hours?.not() ?: DateFormat.is24HourFormat(context) }
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val title = stringResource(R.string.alarm)
    SettingBox {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(onClickLabel = stringResource(R.string.alarm_change)) { isChoosing = true },
            ) {
                SettingTitle(title)
                Text(
                    text = alarm?.text(is24Hours) ?: "--:--",
                    color = if (alarm?.isOn == true) colors.primary else colors.onSurfaceVariant,
                    style = MaterialTheme.typography.headlineLarge,
                )
            }
            Box(Modifier.padding(start = 16.dp)) {
                Switch(
                    checked = alarm?.isOn == true,
                    onCheckedChange = { if (alarm != null) onSet(alarm.copy(isOn = it)) },
                    modifier = Modifier.semantics { contentDescription = title },
                    enabled = alarm != null,
                    colors = switchColors(),
                )
            }
        }
    }
    if (isChoosing) {
        AlarmDialog(
            alarm = alarm ?: FIRST_ALARM,
            is24Hours = is24Hours,
            onChoose = {
                isChoosing = false
                onSet(it)
            },
            onDismiss = { isChoosing = false },
        )
    }
}

private fun Alarm.text(is24Hours: Boolean): String =
    LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern(if (is24Hours) "HH:mm" else "h:mm a"))
