package dev.androne.aurabox.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dev.androne.aurabox.R
import dev.androne.aurabox.protocol.BoxState
import dev.androne.aurabox.protocol.SetVolume
import kotlin.math.roundToInt

/** Below this share of the volume, its icon is past the coloured part. */
private const val ICON_END = 0.17f

/** The touched button takes this share of the width of its neighbours. */
private const val PRESSED_GROWTH = 0.12f

/** A pill; its corners tighten when it is pressed or on. */
private val Pill = RoundedCornerShape(50)

private val GAP = 16.dp
private val SLIDER_HEIGHT = 64.dp

/** The highest of the controls. The others leave as much room, so that the screen of the box stays in place. */
internal val musicHeight: Dp
    @Composable @ReadOnlyComposable
    get() = LocalButtonHeight.current + GAP + SLIDER_HEIGHT

private enum class Controls { MUSIC, WAKE, CONNECT, BLUETOOTH, ALLOW, SEARCH, RETRY, GUIDE, NONE }

@Composable
internal fun HomeControls(
    state: HomeState,
    actions: HomeActions,
) {
    val box = (state as? HomeState.Connected)?.box
    val controls =
        when (state) {
            HomeState.BluetoothOff -> Controls.BLUETOOTH
            HomeState.NotAllowed -> Controls.ALLOW
            HomeState.NoBox -> Controls.CONNECT
            HomeState.Searching -> Controls.SEARCH
            HomeState.Unreachable -> Controls.RETRY
            HomeState.OriginalFirmware -> Controls.GUIDE
            HomeState.Connecting -> Controls.NONE
            is HomeState.Connected -> if (state.box.isOn) Controls.MUSIC else Controls.WAKE
        }
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    AnimatedContent(
        targetState = controls,
        transitionSpec = { (scaleIn(spatial, 0.9f) + fadeIn(effects)) togetherWith fadeOut(effects) },
        contentAlignment = Alignment.TopCenter,
        label = "controls",
    ) { shown ->
        when (shown) {
            Controls.MUSIC -> {
                Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
                    MusicButtons(box?.isPlaying == true, actions)
                    VolumeSlider(box?.volume ?: 0, actions.setVolume)
                }
            }

            Controls.WAKE -> {
                MainButton(R.string.turn_on, { actions.setPower(true) }, icon = R.drawable.ic_power)
            }

            Controls.CONNECT -> {
                TwoButtons(R.string.connect, actions.connect, R.string.demo_try, actions.tryDemo)
            }

            Controls.ALLOW -> {
                TwoButtons(R.string.allow, actions.allow, R.string.demo_try, actions.tryDemo)
            }

            Controls.RETRY -> {
                TwoButtons(R.string.retry, actions.retry, R.string.search_another, actions.searchAnother)
            }

            Controls.GUIDE -> {
                TwoButtons(R.string.guide, actions.openGuide, R.string.search_another, actions.searchAnother)
            }

            Controls.SEARCH -> {
                Box(Modifier.fillMaxWidth(), Alignment.TopCenter) {
                    TextButton(actions.cancelSearch, Modifier.padding(top = LocalButtonHeight.current + 8.dp)) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }

            Controls.BLUETOOTH -> {
                MainButton(R.string.bluetooth_turn_on, actions.turnOnBluetooth)
            }

            Controls.NONE -> {
                Box(Modifier.fillMaxWidth())
            }
        }
    }
}

/** The one thing to do, and a quiet way out. */
@Composable
private fun TwoButtons(
    @StringRes label: Int,
    onClick: () -> Unit,
    @StringRes otherLabel: Int,
    onOther: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        MainButton(label, onClick)
        TextButton(onOther, Modifier.padding(top = 8.dp)) { Text(stringResource(otherLabel)) }
    }
}

/** The one thing to do. */
@Composable
private fun MainButton(
    @StringRes label: Int,
    onClick: () -> Unit,
    @DrawableRes icon: Int? = null,
) {
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(Pill, MaterialTheme.shapes.large),
        modifier = Modifier.fillMaxWidth().height(LocalButtonHeight.current),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, Modifier.padding(end = 12.dp).size(28.dp))
        }
        Text(stringResource(label), style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun MusicButtons(
    isPlaying: Boolean,
    actions: HomeActions,
) {
    val previous = remember { MutableInteractionSource() }
    val play = remember { MutableInteractionSource() }
    val next = remember { MutableInteractionSource() }
    ButtonGroup(
        overflowIndicator = {},
        modifier = Modifier.fillMaxWidth().height(LocalButtonHeight.current),
        expandedRatio = PRESSED_GROWTH,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        customItem({
            SkipButton(
                icon = R.drawable.ic_previous,
                label = R.string.previous,
                onClick = actions.previous,
                interactions = previous,
                modifier = Modifier.weight(1f).animateWidth(previous),
            )
        }, {})
        customItem({
            PlayButton(
                isPlaying = isPlaying,
                onClick = actions.playPause,
                interactions = play,
                modifier = Modifier.weight(1.7f).animateWidth(play),
            )
        }, {})
        customItem({
            SkipButton(
                icon = R.drawable.ic_next,
                label = R.string.next,
                onClick = actions.next,
                interactions = next,
                modifier = Modifier.weight(1f).animateWidth(next),
            )
        }, {})
    }
}

/** A pill that waits, a LED that is lit. */
@Composable
private fun PlayButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    interactions: MutableInteractionSource,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.play)
    val colors = MaterialTheme.colorScheme
    ToggleButton(
        checked = isPlaying,
        onCheckedChange = { onClick() },
        modifier = modifier.fillMaxHeight().semantics { contentDescription = label },
        shapes = ToggleButtonShapes(Pill, MaterialTheme.shapes.medium, MaterialTheme.shapes.large),
        colors =
            ToggleButtonDefaults.colors(
                containerColor = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
                checkedContainerColor = colors.primaryContainer,
                checkedContentColor = colors.onPrimaryContainer,
            ),
        contentPadding = PaddingValues(0.dp),
        interactionSource = interactions,
    ) {
        Icon(
            painter = painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
            contentDescription = null,
            modifier = Modifier.size(40.dp),
        )
    }
}

@Composable
private fun SkipButton(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    onClick: () -> Unit,
    interactions: MutableInteractionSource,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(Pill, MaterialTheme.shapes.medium),
        modifier = modifier.fillMaxHeight(),
        colors = ButtonDefaults.filledTonalButtonColors(),
        contentPadding = PaddingValues(0.dp),
        interactionSource = interactions,
    ) {
        Icon(painterResource(icon), stringResource(label), Modifier.size(32.dp))
    }
}

private fun share(volume: Int) = volume.toFloat() / BoxState.FULL_VOLUME

@Composable
private fun VolumeSlider(
    volume: Int,
    onChange: (Int) -> Unit,
) {
    val slider = remember { SliderState(share(volume)) }
    var isHeld by remember { mutableStateOf(false) }
    LaunchedEffect(volume, isHeld) { if (!isHeld) slider.value = share(volume) }
    val interactions = remember { MutableInteractionSource() }
    val label = stringResource(R.string.volume)
    val colors = MaterialTheme.colorScheme
    val sliderColors =
        SliderDefaults.colors(
            thumbColor = colors.onSurface,
            activeTrackColor = colors.primaryContainer,
            inactiveTrackColor = colors.surfaceContainerHigh,
        )
    Box(contentAlignment = Alignment.CenterStart) {
        Slider(
            state = slider,
            onValueChange = { new ->
                val step = (new * SetVolume.STEPS).roundToInt()
                if (step != (slider.value * SetVolume.STEPS).roundToInt()) onChange(step)
                isHeld = true
                slider.value = new
            },
            onValueChangeFinished = { isHeld = false },
            modifier = Modifier.semantics { contentDescription = label },
            colors = sliderColors,
            interactionSource = interactions,
            thumb = {
                SliderDefaults.Thumb(interactions, colors = sliderColors, thumbSize = DpSize(4.dp, SLIDER_HEIGHT))
            },
            track = {
                SliderDefaults.Track(
                    sliderState = it,
                    trackCornerSize = 18.dp,
                    modifier = Modifier.height(52.dp),
                    colors = sliderColors,
                    drawStopIndicator = null,
                    trackInsideCornerSize = 4.dp,
                )
            },
        )
        Icon(
            painter = painterResource(R.drawable.ic_volume),
            contentDescription = null,
            modifier = Modifier.padding(start = 16.dp).size(24.dp),
            tint = if (slider.value > ICON_END) colors.onPrimaryContainer else colors.onSurfaceVariant,
        )
    }
}
