package dev.androne.aurabox.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.androne.aurabox.R
import dev.androne.aurabox.led.FRONT
import dev.androne.aurabox.led.LedScreen
import dev.androne.aurabox.link.screen.bluetooth
import dev.androne.aurabox.link.screen.draw
import dev.androne.aurabox.link.screen.scenery
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Picture
import dev.androne.aurabox.protocol.View
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

/**
 * The box, large, and what is done to it all day.
 *
 * @param now the time in milliseconds, read each time the screen of the box is drawn.
 * @param hasNews whether the settings have an update to tell.
 */
@Composable
fun HomeScreen(
    state: HomeState,
    now: () -> Long,
    actions: HomeActions,
    modifier: Modifier = Modifier,
    hasNews: Boolean = false,
) {
    val connected = state as? HomeState.Connected
    val swipe = rememberViewSwipe(connected?.shownView)
    HomeLayout(
        modifier = modifier,
        bar = { HomeBar(connected, hasNews, actions) },
        screen = {
            if (connected?.box?.isOn == true) {
                SwipedScreen(swipe, connected, now, onShow = actions.show)
            } else {
                LedScreen(picture = { state.waitingPicture(now()) })
            }
        },
        title = {
            HomeTitle(state.title(swipe.nearest))
            Box(Modifier.padding(top = 8.dp).height(8.dp)) {
                if (connected?.box?.isOn == true) ViewDots(swipe.nearest)
            }
        },
        hint = { state.hint?.let { HomeHint(it) } },
        controls = { Box(Modifier.heightIn(min = musicHeight)) { HomeControls(state, actions) } },
    )
}

/** Null for a picture, which is none of the views. */
internal val HomeState.Connected.shownView: View? get() = if (picture == null) box.view else null

private fun HomeState.waitingPicture(now: Long): Picture =
    when (this) {
        HomeState.BluetoothOff, HomeState.NotAllowed -> bluetooth(LedColor.WHITE)
        HomeState.Searching, HomeState.Connecting -> bluetooth(LedColor.BLUE, LedColor.CYAN, now)
        is HomeState.Connected -> Picture.BLACK
        else -> bluetooth(LedColor.BLUE)
    }

/** Large text does not push the screen of the box away. */
private val HIGHEST_TITLE = 72.dp

@StringRes
private fun HomeState.title(view: View?): Int =
    when (this) {
        HomeState.BluetoothOff -> {
            R.string.bluetooth_off
        }

        HomeState.NotAllowed -> {
            R.string.not_allowed
        }

        HomeState.NoBox -> {
            R.string.no_box
        }

        HomeState.Searching -> {
            R.string.searching
        }

        HomeState.Connecting -> {
            R.string.connecting
        }

        HomeState.Unreachable -> {
            R.string.unreachable
        }

        HomeState.OriginalFirmware -> {
            R.string.original_firmware
        }

        is HomeState.Connected -> {
            when {
                !box.isOn -> R.string.standby
                view == null && picture != null -> R.string.drawing
                else -> view.title
            }
        }
    }

@get:StringRes
private val HomeState.hint: Int?
    get() =
        when (this) {
            HomeState.NotAllowed -> R.string.not_allowed_hint
            HomeState.NoBox, HomeState.Searching -> R.string.pairing_hint
            HomeState.Unreachable -> R.string.unreachable_hint
            HomeState.OriginalFirmware -> R.string.original_firmware_hint
            else -> null
        }

@get:StringRes
internal val View?.title: Int
    get() =
        when (this) {
            View.CLOCK -> R.string.view_clock
            View.TEMPERATURE -> R.string.view_temperature
            View.LAMP -> R.string.view_lamp
            View.MUSIC -> R.string.view_music
            View.FOREST -> R.string.view_forest
            View.PARTY -> R.string.view_party
            View.RAINBOW -> R.string.view_rainbow
            View.COUNTDOWN -> R.string.view_countdown
            View.PULSE -> R.string.view_pulse
            View.FIRE -> R.string.view_fire
            View.RAIN -> R.string.view_rain
            View.SONG -> R.string.view_song
            null -> R.string.view_other
        }

@Composable
private fun HomeBar(
    connected: HomeState.Connected?,
    hasNews: Boolean,
    actions: HomeActions,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(56.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (connected?.isDemo == true) DemoButton(actions.leaveDemo) else HomeName()
        }
        if (connected != null) Battery(connected.box.battery, connected.box.isPlugged)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box {
                BarButton(
                    icon = R.drawable.ic_settings,
                    label = if (hasNews) R.string.settings_news else R.string.settings,
                    onClick = actions.openSettings,
                )
                if (hasNews) NewsDot(Modifier.align(Alignment.TopEnd))
            }
            if (connected?.box?.isOn == true) {
                BarButton(R.drawable.ic_power, R.string.turn_off, onClick = { actions.setPower(false) })
            }
        }
    }
}

@Composable
private fun HomeName() {
    Text(
        text = stringResource(R.string.app_name),
        autoSize =
            TextAutoSize.StepBased(
                minFontSize = 8.sp,
                maxFontSize = MaterialTheme.typography.titleLarge.fontSize,
            ),
        maxLines = 1,
        style = MaterialTheme.typography.titleLarge.copy(lineHeight = TextUnit.Unspecified),
    )
}

/** One LED, lit. */
@Composable
internal fun NewsDot(modifier: Modifier = Modifier) {
    Spacer(modifier.size(12.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp)))
}

@Composable
internal fun BarButton(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
) {
    FilledTonalIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(CircleShape, MaterialTheme.shapes.medium),
        modifier = modifier.size(48.dp),
        enabled = isEnabled,
    ) {
        Icon(painterResource(icon), stringResource(label))
    }
}

/** Says that this is no real box, and leaves it. */
@Composable
private fun DemoButton(onLeave: () -> Unit) {
    val label = stringResource(R.string.demo_leave)
    FilledTonalButton(
        onClick = onLeave,
        shapes = ButtonDefaults.shapes(CircleShape, MaterialTheme.shapes.small),
        modifier = Modifier.height(32.dp).semantics { onClick(label, null) },
        contentPadding = PaddingValues(start = 12.dp, end = 8.dp),
    ) {
        Text(stringResource(R.string.demo), maxLines = 1, style = MaterialTheme.typography.labelLarge)
        Icon(
            painterResource(R.drawable.ic_close),
            contentDescription = null,
            Modifier.padding(start = 4.dp).size(16.dp),
        )
    }
}

/** The views slide under the LEDs with the finger, one column at a time. */
@Composable
private fun SwipedScreen(
    swipe: ViewSwipe,
    state: HomeState.Connected,
    now: () -> Long,
    onShow: (View) -> Unit,
) {
    val latest by rememberUpdatedState(state)
    val show by rememberUpdatedState(onShow)
    val scope = rememberCoroutineScope()
    val motion = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val opens = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    val haptic = LocalHapticFeedback.current
    var dot by remember { mutableFloatStateOf(1f) }
    val description = stringResource(R.string.screen, stringResource(state.title(swipe.nearest)))
    val nextLabel = stringResource(R.string.next_view)
    val previousLabel = stringResource(R.string.previous_view)

    val opening = remember { Animatable(0f) }
    LaunchedEffect(Unit) { opening.animateTo(1f, opens) }

    fun move(way: Int) {
        show(swipe.turn(way))
        scope.launch { swipe.settle(motion) }
    }

    LaunchedEffect(swipe) {
        snapshotFlow { swipe.shift }.drop(1).collect { haptic.performHapticFeedback(HapticFeedbackType.SegmentTick) }
    }
    LedScreen(
        picture = {
            val at = now()
            val scenery = latest.box.scenery(timeAt(at), at, latest.isFahrenheit)
            swipe
                .picture { view ->
                    view?.let { draw(it, scenery, at) } ?: latest.picture ?: Picture.BLACK
                }.opened(opening.value)
        },
        modifier =
            Modifier
                .onSizeChanged { dot = it.width.toFloat() / FRONT }
                .draggable(
                    state = rememberDraggableState { pixels -> swipe.drag(pixels / dot) },
                    orientation = Orientation.Horizontal,
                    onDragStarted = { swipe.hold() },
                    onDragStopped = { velocity ->
                        swipe.release(velocity / dot)?.let(show)
                        swipe.settle(motion)
                    },
                ).clickable(interactionSource = null, indication = null, onClickLabel = nextLabel) { move(1) }
                .semantics {
                    contentDescription = description
                    customActions =
                        listOf(
                            CustomAccessibilityAction(previousLabel) {
                                move(-1)
                                true
                            },
                        )
                },
    )
}

/** The box lights up from its middle, from 0 for nothing to 1 for all. */
private fun Picture.opened(share: Float): Picture {
    if (share >= 1f) return this
    val middle = (Picture.SIZE - 1) / 2f
    return Picture { x, y ->
        if (maxOf(abs(x - middle), abs(y - middle)) < share * Picture.SIZE / 2) this[x, y] else LedColor.BLACK
    }
}

internal fun timeAt(now: Long): LocalTime = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalTime()

@Composable
private fun HomeTitle(
    @StringRes title: Int,
) {
    val style = MaterialTheme.typography.displayLarge
    val height = with(LocalDensity.current) { minOf(style.lineHeight.toDp(), HIGHEST_TITLE) }
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    AnimatedContent(
        targetState = title,
        transitionSpec = {
            (slideInVertically(spatial) { it / 3 } + fadeIn(effects)) togetherWith
                (slideOutVertically(spatial) { -it / 3 } + fadeOut(effects))
        },
        label = "title",
    ) { shown ->
        Box(
            modifier = Modifier.fillMaxWidth().height(height),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = stringResource(shown),
                modifier =
                    Modifier.semantics {
                        heading()
                        liveRegion = LiveRegionMode.Polite
                    },
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize),
                maxLines = 1,
                style = style.copy(lineHeight = TextUnit.Unspecified),
            )
        }
    }
}

/** One sentence, when the title does not say what to do. */
@Composable
private fun HomeHint(
    @StringRes hint: Int,
) {
    Text(
        text = stringResource(hint),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyLarge,
    )
}

/** Which view of all, each a LED. */
@Composable
private fun ViewDots(view: View?) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (each in SWIPED_VIEWS) {
            val isShown = each == view
            val width by animateDpAsState(
                targetValue = if (isShown) 24.dp else 8.dp,
                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                label = "dot",
            )
            val color = with(MaterialTheme.colorScheme) { if (isShown) onSurface else outlineVariant }
            Spacer(
                Modifier
                    .width(width)
                    .height(8.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color),
            )
        }
    }
}
