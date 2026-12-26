package dev.androne.aurabox.settings

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.androne.aurabox.R
import dev.androne.aurabox.protocol.Alarm

/** Under this, the dial does not fit. */
private val DIAL_HEIGHT = 600.dp

/** Whoever chooses a time wants it to ring. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AlarmDialog(
    alarm: Alarm,
    is24Hours: Boolean,
    onChoose: (Alarm) -> Unit,
    onDismiss: () -> Unit,
) {
    val time = rememberTimePickerState(alarm.hour, alarm.minute, is24Hours)
    TimePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({ onChoose(alarm.copy(hour = time.hour, minute = time.minute, isOn = true)) }) {
                Text(stringResource(R.string.ok))
            }
        },
        title = { SettingTitle(stringResource(R.string.alarm)) },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) {
        if (LocalWindowInfo.current.containerDpSize.height < DIAL_HEIGHT) TimeInput(time) else TimePicker(time)
    }
}
