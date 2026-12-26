package dev.androne.aurabox.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.androne.aurabox.R
import dev.androne.aurabox.protocol.BoxState

/** At this step and under, the battery is worth a word. */
private const val LOW = 1

/** From this width on, less with large text, the words fit beside the name of the application. */
private val ROOMY = 360.dp

/** @param level from 0 to [BoxState.FULL_BATTERY]. */
@Composable
internal fun Battery(
    level: Int,
    isPlugged: Boolean,
    modifier: Modifier = Modifier,
) {
    val isLow = level <= LOW && !isPlugged
    val hasRoom = with(LocalWindowInfo.current.containerDpSize) { width / LocalDensity.current.fontScale >= ROOMY }
    val share = level.coerceIn(0, BoxState.FULL_BATTERY).toFloat() / BoxState.FULL_BATTERY
    val color = with(MaterialTheme.colorScheme) { if (isLow) error else onSurfaceVariant }
    val percent = stringResource(R.string.battery, (share * 100).toInt())
    val description = if (isPlugged) "$percent, ${stringResource(R.string.plugged)}" else percent
    Row(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLow && hasRoom) {
            Text(
                stringResource(R.string.battery_low),
                color = color,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        if (isPlugged) Icon(painterResource(R.drawable.ic_bolt), null, Modifier.size(18.dp), color)
        Canvas(Modifier.size(28.dp, 14.dp)) {
            val line = 1.5.dp.toPx()
            val end = 3.dp.toPx()
            val body = Size(size.width - end - line, size.height - line)
            drawRoundRect(color, Offset(line / 2, line / 2), body, CornerRadius(4.dp.toPx()), Stroke(line))
            val gap = 3.dp.toPx()
            val full = Size(size.width - end - 2 * gap, size.height - 2 * gap)
            val part = Size(full.width * share, full.height)
            if (share > 0) drawRoundRect(color, Offset(gap, gap), part, CornerRadius(1.5.dp.toPx()))
            val tip = Size(2.dp.toPx(), size.height / 3)
            drawRoundRect(color, Offset(size.width - tip.width, size.height / 3), tip, CornerRadius(1.dp.toPx()))
        }
    }
}
