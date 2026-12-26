package dev.androne.aurabox.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.androne.aurabox.R
import dev.androne.aurabox.home.BarButton
import dev.androne.aurabox.home.HomeState
import dev.androne.aurabox.updates.Updates
import dev.androne.aurabox.updates.Version

private val WIDEST = 480.dp

/**
 * What is set once in a while. Without a box that is on, only the updates.
 *
 * @param version the one of this application.
 * @param now the time in milliseconds, read each time a view is drawn.
 */
@Composable
fun SettingsScreen(
    state: HomeState,
    updates: Updates,
    version: Version,
    now: () -> Long,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val connected = state as? HomeState.Connected
    val news = updates.news(connected, version)
    CompositionLocalProvider(LocalContentColor provides colors.onBackground) {
        Box(modifier.fillMaxSize().background(colors.background), Alignment.TopCenter) {
            Column(
                modifier =
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 24.dp)
                        .widthIn(max = WIDEST),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SettingsBar(actions.close)
                news.firmware?.let { NewsCard(it, isFirmware = true, actions.openGuide) }
                news.application?.let { NewsCard(it, isFirmware = false, actions.openDownload) }
                if (connected?.box?.isOn == true) BoxSettings(connected, now, actions)
                UpdatesCard(connected, updates, version, actions)
                TextButton(actions.openAuthor, Modifier.align(Alignment.CenterHorizontally)) {
                    Text(stringResource(R.string.author))
                }
            }
        }
    }
}

@Composable
private fun SettingsBar(onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(56.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarButton(R.drawable.ic_back, R.string.back, onClose)
        Text(
            text = stringResource(R.string.settings),
            modifier = Modifier.semantics { heading() },
            maxLines = 1,
            style = MaterialTheme.typography.headlineSmall,
        )
    }
}
