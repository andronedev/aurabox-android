package dev.androne.aurabox.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Smaller on a small phone, so that the screen of the box keeps its place. */
internal val LocalButtonHeight = compositionLocalOf { 88.dp }

private val SMALL_HEIGHT = 640.dp
private val WIDEST = 480.dp
private val SMALLEST_SCREEN = 128.dp

/**
 * The screen of the box takes all the room the rest leaves. When even a small one does not fit, all of it scrolls.
 * On a screen that lies, it stands on the left.
 */
@Composable
internal fun HomeLayout(
    bar: @Composable () -> Unit,
    screen: @Composable () -> Unit,
    title: @Composable () -> Unit,
    hint: @Composable () -> Unit,
    controls: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxSize().background(colors.background), Alignment.TopCenter) {
        val insets = WindowInsets.safeDrawing.asPaddingValues()
        val direction = LocalLayoutDirection.current
        val isSmall = maxHeight < SMALL_HEIGHT
        val edge = if (isSmall) 20.dp else 24.dp
        val around =
            PaddingValues(
                start = insets.calculateStartPadding(direction) + edge,
                top = insets.calculateTopPadding() + if (isSmall) 4.dp else 8.dp,
                end = insets.calculateEndPadding(direction) + edge,
                bottom = insets.calculateBottomPadding() + edge,
            )
        val height = maxHeight - around.calculateTopPadding() - around.calculateBottomPadding()
        CompositionLocalProvider(
            LocalContentColor provides colors.onBackground,
            LocalButtonHeight provides if (isSmall) 60.dp else 92.dp,
        ) {
            if (maxWidth > maxHeight) {
                val side = minOf(height, (maxWidth - edge) / 2 - edge)
                Row(Modifier.padding(around), Arrangement.spacedBy(edge * 2), Alignment.CenterVertically) {
                    Box(Modifier.size(side)) { screen() }
                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).heightIn(min = height),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        bar()
                        Column {
                            title()
                            hint()
                        }
                        controls()
                    }
                }
            } else {
                Standing(
                    height = height,
                    bar = bar,
                    screen = screen,
                    title = title,
                    hint = hint,
                    controls = controls,
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(around).widthIn(max = WIDEST),
                )
            }
        }
    }
}

@Composable
private fun Standing(
    height: Dp,
    bar: @Composable () -> Unit,
    screen: @Composable () -> Unit,
    title: @Composable () -> Unit,
    hint: @Composable () -> Unit,
    controls: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        contents = listOf(bar, screen, { Column { title() } }, { Box { hint() } }, { Box { controls() } }),
        modifier = modifier,
    ) { (bars, screens, titles, hints, controls), constraints ->
        val width = constraints.maxWidth
        val loose = Constraints(maxWidth = width)
        val gap = (if (height < SMALL_HEIGHT) 12.dp else 16.dp).roundToPx()
        val top = bars.first().measure(loose)
        val name = titles.first().measure(loose)
        val bottom = controls.first().measure(loose)
        val more = hints.first().measure(loose)
        val taken = top.height + name.height + bottom.height + 3 * gap
        val room = height.roundToPx() - taken
        // The hint takes the room that is left, and pushes the screen only when there is none.
        val widest = minOf(width, maxOf(room, SMALLEST_SCREEN.roundToPx()))
        val boxAt = top.height + gap / 2 + maxOf(room - widest, 0) / 3
        val nameAt = boxAt + widest + gap + maxOf(room - widest, 0) / 8
        val under = maxOf(room - widest, 0) - (nameAt - boxAt - widest - gap) - (boxAt - top.height - gap / 2)
        val side = maxOf(widest - maxOf(more.height - under, 0), minOf(widest, SMALLEST_SCREEN.roundToPx()))
        val box = screens.first().measure(Constraints.fixed(side, side))
        val hintAt = nameAt - widest + side + name.height
        val total = maxOf(taken + maxOf(room, widest), hintAt + more.height + gap + bottom.height)
        layout(width, total) {
            top.place(0, 0)
            box.place((width - side) / 2, boxAt)
            name.place(0, nameAt - widest + side)
            more.place(0, hintAt)
            bottom.place(0, total - bottom.height)
        }
    }
}
