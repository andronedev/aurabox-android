package dev.androne.aurabox.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.androne.aurabox.R
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.SetBrightness
import dev.androne.aurabox.theme.light
import kotlin.math.roundToInt

private val CHOICE_HEIGHT = 44.dp

/** A LED, and the circle of what waits to be touched. */
private val LED_CORNER = 10.dp

@Composable
internal fun SettingBox(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Box(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
internal fun SettingTitle(
    text: String,
    modifier: Modifier = Modifier,
) = Text(text, modifier, style = MaterialTheme.typography.titleMedium)

/** A name above what it sets. */
@Composable
internal fun SettingCard(
    title: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    content: @Composable () -> Unit,
) {
    SettingBox(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                SettingTitle(title)
                if (value != null) {
                    Text(value, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                }
            }
            content()
        }
    }
}

/** A name beside what it sets, or above when the text is large. */
@Composable
internal fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    SettingBox(modifier) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            SettingTitle(title, Modifier.padding(end = 12.dp))
            content()
        }
    }
}

/** One of a few: a pill waits, a rounded square is chosen. */
@Composable
internal fun <T> Choices(
    choices: List<T>,
    chosen: T?,
    label: @Composable (T) -> String,
    onChoose: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().selectableGroup(), Arrangement.spacedBy(6.dp)) {
        for (choice in choices) {
            ToggleButton(
                checked = choice == chosen,
                onCheckedChange = { onChoose(choice) },
                modifier = Modifier.weight(1f).height(CHOICE_HEIGHT).semantics { role = Role.RadioButton },
                shapes =
                    ToggleButtonShapes(
                        shape = RoundedCornerShape(50),
                        pressedShape = MaterialTheme.shapes.small,
                        checkedShape = MaterialTheme.shapes.medium,
                    ),
                colors =
                    ToggleButtonDefaults.colors(
                        containerColor = colors.surfaceContainerHighest,
                        contentColor = colors.onSurface,
                        checkedContainerColor = colors.primaryContainer,
                        checkedContentColor = colors.onPrimaryContainer,
                    ),
                contentPadding = PaddingValues(horizontal = 6.dp),
            ) {
                val style = MaterialTheme.typography.labelLarge
                Text(
                    text = label(choice),
                    autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize),
                    maxLines = 1,
                    style = style.copy(lineHeight = TextUnit.Unspecified, textAlign = TextAlign.Center),
                )
            }
        }
    }
}

/** A small screen to choose: a ring goes around the one that is shown. */
@Composable
internal fun Modifier.screenChoice(
    isShown: Boolean,
    onClick: () -> Unit,
): Modifier {
    val shape = RoundedCornerShape(14.dp)
    val ring by animateColorAsState(
        targetValue = if (isShown) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "ring",
    )
    return clip(shape)
        .selectable(isShown, role = Role.RadioButton, onClick = onClick)
        .border(3.dp, ring, shape)
}

/** The seven colours of a lit LED. */
internal val LIT_COLORS = LedColor.entries - LedColor.BLACK

/** Colours of a LED. None is chosen while the box does not say it. */
@Composable
internal fun LedColors(
    chosen: LedColor?,
    onChoose: (LedColor) -> Unit,
    modifier: Modifier = Modifier,
    colors: List<LedColor> = LIT_COLORS,
) {
    Row(modifier.fillMaxWidth().selectableGroup(), Arrangement.spacedBy(6.dp)) {
        for (color in colors) {
            val isChosen = color == chosen
            val name = stringResource(color.title)
            val edge =
                with(MaterialTheme.colorScheme) {
                    if (color == LedColor.BLACK) outline else outlineVariant.copy(alpha = 0.6f)
                }
            val corner by animateDpAsState(
                targetValue = if (isChosen) LED_CORNER else CHOICE_HEIGHT / 2,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "corner",
            )
            val inset by animateDpAsState(
                targetValue = if (isChosen) 0.dp else 6.dp,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "inset",
            )
            val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
            Box(
                Modifier
                    .weight(1f)
                    .height(CHOICE_HEIGHT)
                    .selectable(
                        selected = isChosen,
                        interactionSource = null,
                        indication = null,
                        role = Role.RadioButton,
                        onClick = { onChoose(color) },
                    ).semantics { contentDescription = name }
                    .wrapContentHeight()
                    .aspectRatio(1f)
                    .padding(inset.coerceAtLeast(0.dp))
                    .background(color.light, shape)
                    .border(1.dp, edge, shape),
            )
        }
    }
}

private val LedColor.title: Int
    get() =
        when (this) {
            LedColor.BLACK -> R.string.color_black
            LedColor.WHITE -> R.string.color_white
            LedColor.RED -> R.string.color_red
            LedColor.GREEN -> R.string.color_green
            LedColor.YELLOW -> R.string.color_yellow
            LedColor.BLUE -> R.string.color_blue
            LedColor.MAGENTA -> R.string.color_magenta
            LedColor.CYAN -> R.string.color_cyan
        }

/** A LED for each step, touched or followed with a finger. All are off while the box does not say it. */
@Composable
internal fun Brightness(
    step: Int?,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.brightness)
    val haptic = LocalHapticFeedback.current
    val latest by rememberUpdatedState(step)
    val change by rememberUpdatedState(onChange)

    fun set(new: Int) {
        val asked = new.coerceIn(1, SetBrightness.FULL)
        if (asked == latest) return
        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        change(asked)
    }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .pointerInput(Unit) { detectTapGestures { set((it.x * SetBrightness.FULL / size.width).toInt() + 1) } }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { touch, _ ->
                        set((touch.position.x * SetBrightness.FULL / size.width).toInt() + 1)
                    }
                }.semantics {
                    contentDescription = label
                    val range = 1f..SetBrightness.FULL.toFloat()
                    progressBarRangeInfo =
                        ProgressBarRangeInfo((step ?: 1).toFloat().coerceIn(range), range, SetBrightness.FULL - 2)
                    setProgress {
                        set(it.roundToInt())
                        true
                    }
                },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (each in 1..SetBrightness.FULL) {
            val colors = MaterialTheme.colorScheme
            val color by animateColorAsState(
                targetValue = if (each <= (step ?: 0)) colors.primaryContainer else colors.surfaceContainerHighest,
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "step",
            )
            Spacer(
                Modifier
                    .weight(1f)
                    .height(CHOICE_HEIGHT)
                    .clip(RoundedCornerShape(LED_CORNER))
                    .background(color),
            )
        }
    }
}

@Composable
internal fun switchColors() =
    with(MaterialTheme.colorScheme) {
        SwitchDefaults.colors(
            checkedThumbColor = onPrimaryContainer,
            checkedTrackColor = primaryContainer,
            checkedBorderColor = primaryContainer,
            uncheckedTrackColor = surfaceContainerHighest,
        )
    }
