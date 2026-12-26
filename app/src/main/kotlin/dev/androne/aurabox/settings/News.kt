package dev.androne.aurabox.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.androne.aurabox.R
import dev.androne.aurabox.home.HomeState
import dev.androne.aurabox.home.NewsDot
import dev.androne.aurabox.updates.Release
import dev.androne.aurabox.updates.Updates
import dev.androne.aurabox.updates.Version
import dev.androne.aurabox.updates.toVersion

/** What is newer than what is installed. */
data class News(
    val firmware: Release?,
    val application: Release?,
) {
    val isEmpty get() = firmware == null && application == null
}

/** Nothing is said of a box that is not there, nor of the one of the demo. */
fun Updates.news(
    box: HomeState.Connected?,
    version: Version,
) = News(
    firmware = firmware?.takeIf { box != null && !box.isDemo && it.version > box.version.toVersion() },
    application = application?.takeIf { it.version > version },
)

/** One line, which opens on what is new and how to get it. */
@Composable
internal fun NewsCard(
    release: Release,
    isFirmware: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val turn by animateFloatAsState(
        targetValue = if (isOpen) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "arrow",
    )
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
    ) {
        Column {
            Row(
                modifier =
                    Modifier
                        .clickable(onClickLabel = stringResource(R.string.whats_new)) { isOpen = !isOpen }
                        .heightIn(min = 60.dp)
                        .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NewsDot()
                val name = if (isFirmware) R.string.news_firmware else R.string.news_application
                SettingTitle(stringResource(name, "${release.version}"), Modifier.weight(1f))
                Icon(painterResource(R.drawable.ic_down), contentDescription = null, Modifier.rotate(turn))
            }
            AnimatedVisibility(isOpen) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (release.notes.isNotEmpty()) Text(release.notes, style = MaterialTheme.typography.bodyMedium)
                    if (isFirmware) {
                        Text(stringResource(R.string.news_by_usb), style = MaterialTheme.typography.titleSmall)
                    }
                    Button(
                        onClick = onOpen,
                        shapes = ButtonDefaults.shapes(CircleShape, MaterialTheme.shapes.medium),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        colors = ButtonDefaults.buttonColors(colors.primaryContainer, colors.onPrimaryContainer),
                    ) {
                        Text(stringResource(if (isFirmware) R.string.guide else R.string.download))
                    }
                }
            }
        }
    }
}

/** The versions installed, and how to look for others. */
@Composable
internal fun UpdatesCard(
    connected: HomeState.Connected?,
    updates: Updates,
    version: Version,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
) {
    SettingCard(stringResource(R.string.updates), modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (connected != null && !connected.isDemo) {
                val firmware = connected.version?.let { "${it.toVersion()}" }
                VersionRow(stringResource(R.string.box), firmware ?: stringResource(R.string.before, "1.1.0"))
            }
            VersionRow(stringResource(R.string.application), "$version")
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .toggleable(updates.isAutomatic, role = Role.Switch, onValueChange = actions.setAutomatic),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.updates_daily), Modifier.weight(1f))
                Switch(updates.isAutomatic, onCheckedChange = null, colors = switchColors())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    onClick = actions.check,
                    shapes = ButtonDefaults.shapes(CircleShape, MaterialTheme.shapes.medium),
                    enabled = updates.check != Updates.Check.RUNNING,
                ) {
                    Text(stringResource(R.string.updates_check))
                }
                val answer =
                    when (updates.check) {
                        Updates.Check.NONE, Updates.Check.RUNNING -> null
                        Updates.Check.NO_ANSWER -> R.string.updates_no_answer
                        Updates.Check.DONE -> R.string.updates_none.takeIf { updates.news(connected, version).isEmpty }
                    }
                Text(
                    text = answer?.let { stringResource(it) }.orEmpty(),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun VersionRow(
    name: String,
    version: String,
) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(name)
        Text(version, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
