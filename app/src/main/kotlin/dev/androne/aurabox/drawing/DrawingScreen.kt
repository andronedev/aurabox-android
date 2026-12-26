package dev.androne.aurabox.drawing

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.androne.aurabox.R
import dev.androne.aurabox.home.BarButton
import dev.androne.aurabox.home.HomeLayout
import dev.androne.aurabox.home.LocalButtonHeight
import dev.androne.aurabox.led.FRONT
import dev.androne.aurabox.led.LedScreen
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Picture
import dev.androne.aurabox.settings.LIT_COLORS
import dev.androne.aurabox.settings.LedColors
import dev.androne.aurabox.settings.screenChoice
import kotlin.math.floor

/** What a finger can do on the drawing. */
data class DrawingActions(
    val close: () -> Unit = {},
    /** From null when the finger lands. */
    val paint: (from: Dot?, to: Dot, color: LedColor) -> Unit = { _, _, _ -> },
    val undo: () -> Unit = {},
    val clear: () -> Unit = {},
    val replace: (Picture) -> Unit = {},
    val toggleKept: () -> Unit = {},
)

/** The LEDs under the finger. The box shows them as they change. */
@Composable
fun DrawingScreen(
    state: DrawingState,
    actions: DrawingActions,
    modifier: Modifier = Modifier,
) {
    var color by rememberSaveable { mutableStateOf(LedColor.CYAN) }
    HomeLayout(
        modifier = modifier,
        bar = { DrawingBar(state, actions) },
        screen = { Canvas(state.picture, color, actions.paint) },
        title = {
            LedColors(
                chosen = color,
                onChoose = { color = it },
                modifier = Modifier.padding(vertical = 8.dp),
                colors = LIT_COLORS + LedColor.BLACK,
            )
        },
        hint = {},
        controls = { KeptDrawings(state, actions) },
    )
}

@Composable
private fun DrawingBar(
    state: DrawingState,
    actions: DrawingActions,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(56.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarButton(R.drawable.ic_back, R.string.back, actions.close)
        val style = MaterialTheme.typography.headlineSmall
        Text(
            text = stringResource(R.string.drawing),
            modifier = Modifier.weight(1f).padding(start = 8.dp).semantics { heading() },
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize),
            maxLines = 1,
            style = style.copy(lineHeight = TextUnit.Unspecified),
        )
        BarButton(R.drawable.ic_undo, R.string.undo, actions.undo, isEnabled = state.canUndo)
        BarButton(R.drawable.ic_clear, R.string.clear, actions.clear, isEnabled = state.picture != Picture.BLACK)
    }
}

@Composable
private fun Canvas(
    picture: Picture,
    color: LedColor,
    onPaint: (from: Dot?, to: Dot, color: LedColor) -> Unit,
) {
    val paint by rememberUpdatedState(onPaint)
    val brush by rememberUpdatedState(color)
    val haptic = LocalHapticFeedback.current
    val description = stringResource(R.string.screen, stringResource(R.string.drawing))
    LedScreen(
        picture = { picture },
        modifier =
            Modifier
                .semantics { contentDescription = description }
                .pointerInput(Unit) {
                    fun dotAt(place: Offset): Dot {
                        val dot = size.width.toFloat() / FRONT
                        return Dot(floor(place.x / dot).toInt() - 1, floor(place.y / dot).toInt() - 1)
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown().also { it.consume() }
                        var last = dotAt(down.position)
                        paint(null, last, brush)
                        while (true) {
                            val touch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            touch.consume()
                            if (!touch.pressed) break
                            val dot = dotAt(touch.position)
                            if (dot == last) continue
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            paint(last, dot, brush)
                            last = dot
                        }
                    }
                },
    )
}

/** One button to keep the drawing or no longer, then those kept. */
@Composable
private fun KeptDrawings(
    state: DrawingState,
    actions: DrawingActions,
) {
    val side = LocalButtonHeight.current
    Row(
        modifier = Modifier.fillMaxWidth().height(side),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KeepButton(state, actions.toggleKept, Modifier.size(side))
        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(state.kept) { index, picture ->
                val name = stringResource(R.string.kept_drawing, index + 1)
                LedScreen(
                    picture = { picture },
                    modifier =
                        Modifier
                            .size(side)
                            .screenChoice(picture == state.picture) { actions.replace(picture) }
                            .semantics { contentDescription = name }
                            .padding(6.dp),
                    isShining = false,
                )
            }
        }
    }
}

/** A pill that waits, a LED that is lit. */
@Composable
private fun KeepButton(
    state: DrawingState,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.keep)
    ToggleButton(
        checked = state.isKept,
        onCheckedChange = { onToggle() },
        modifier = modifier.semantics { contentDescription = label },
        enabled = state.picture != Picture.BLACK,
        shapes =
            ToggleButtonShapes(RoundedCornerShape(50), MaterialTheme.shapes.medium, MaterialTheme.shapes.large),
        colors =
            ToggleButtonDefaults.colors(
                containerColor = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer,
                checkedContainerColor = colors.primaryContainer,
                checkedContentColor = colors.onPrimaryContainer,
            ),
        contentPadding = PaddingValues(0.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_keep), contentDescription = null, Modifier.size(28.dp))
        }
    }
}
