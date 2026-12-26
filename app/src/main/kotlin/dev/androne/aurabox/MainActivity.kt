package dev.androne.aurabox

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.androne.aurabox.bluetooth.AndroidBluetooth
import dev.androne.aurabox.bluetooth.PreferencesMemory
import dev.androne.aurabox.bluetooth.Step
import dev.androne.aurabox.bluetooth.rememberBoxFinder
import dev.androne.aurabox.drawing.DrawingActions
import dev.androne.aurabox.drawing.DrawingScreen
import dev.androne.aurabox.drawing.DrawingViewModel
import dev.androne.aurabox.drawing.PreferencesDrawingsMemory
import dev.androne.aurabox.home.HomeActions
import dev.androne.aurabox.home.HomeScreen
import dev.androne.aurabox.home.HomeState
import dev.androne.aurabox.home.accent
import dev.androne.aurabox.link.simulated.SimulatedBox
import dev.androne.aurabox.settings.SettingsActions
import dev.androne.aurabox.settings.SettingsScreen
import dev.androne.aurabox.settings.news
import dev.androne.aurabox.theme.AuraboxTheme
import dev.androne.aurabox.updates.GitHub
import dev.androne.aurabox.updates.PreferencesUpdatesMemory
import dev.androne.aurabox.updates.UpdatesViewModel
import dev.androne.aurabox.updates.Version
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/** The box draws a new picture as often. */
private val PICTURE_TIME = 40.milliseconds

/** How to put our firmware on a box. */
private const val GUIDE = "https://github.com/andronedev/aurabox-firmware/blob/main/docs/install.md"

private const val DOWNLOAD = "https://github.com/andronedev/aurabox-android/releases"

private const val AUTHOR = "https://androne.dev"

/** In the order a finger goes through them. */
private enum class Page { HOME, SETTINGS, DRAWING }

class MainActivity : ComponentActivity() {
    private val bluetooth by lazy { AndroidBluetooth(applicationContext) }
    private val model: BoxViewModel by viewModels {
        viewModelFactory {
            initializer {
                BoxViewModel(
                    bluetooth,
                    PreferencesMemory(applicationContext),
                    SimulatedBox(SystemClock::elapsedRealtime),
                )
            }
        }
    }

    private val drawingModel: DrawingViewModel by viewModels {
        viewModelFactory {
            initializer { DrawingViewModel(PreferencesDrawingsMemory(applicationContext), model::draw) }
        }
    }

    private val updatesModel: UpdatesViewModel by viewModels {
        viewModelFactory {
            initializer {
                UpdatesViewModel(GitHub, PreferencesUpdatesMemory(applicationContext), System::currentTimeMillis)
            }
        }
    }

    private val version by lazy {
        packageManager.getPackageInfo(packageName, 0).versionName?.let(Version::read) ?: Version(0, 0, 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            WhileStarted { model.follow() }
            val find by rememberUpdatedState(rememberBoxFinder(bluetooth, model))
            val updates by updatesModel.state.collectAsStateWithLifecycle()
            WhileStarted { updatesModel.checkDaily() }
            var page by rememberSaveable { mutableStateOf(Page.HOME) }
            val drawing by drawingModel.state.collectAsStateWithLifecycle()
            val now = rememberClock()
            val actions =
                remember {
                    model.actions({ find(it) }, openGuide = { open(GUIDE) }, openSettings = { page = Page.SETTINGS })
                }
            val settingsActions =
                remember {
                    settingsActions(close = { page = Page.HOME }) {
                        drawingModel.open()
                        page = Page.DRAWING
                    }
                }
            val drawingActions = remember { drawingModel.actions(close = { page = Page.SETTINGS }) }
            AuraboxTheme(accent = state.accent) {
                BackHandler(page != Page.HOME) { page = Page.entries[page.ordinal - 1] }
                Pages(page) { shown ->
                    when (shown) {
                        Page.HOME -> {
                            val news = updates.news(state as? HomeState.Connected, version)
                            HomeScreen(state, now, actions, hasNews = !news.isEmpty)
                        }

                        Page.SETTINGS -> {
                            DisposableEffect(Unit) {
                                model.lookAtSettings(true)
                                onDispose { model.lookAtSettings(false) }
                            }
                            SettingsScreen(state, updates, version, now, settingsActions)
                        }

                        Page.DRAWING -> {
                            DrawingScreen(drawing, drawingActions)
                        }
                    }
                }
            }
        }
    }

    private fun settingsActions(
        close: () -> Unit,
        openDrawing: () -> Unit,
    ) = SettingsActions(
        close = close,
        show = model::show,
        openDrawing = openDrawing,
        setLamp = model::setLamp,
        setBrightness = model::setBrightness,
        setSound = model::setSound,
        setAlarm = model::setAlarm,
        setSleepTimer = model::setSleepTimer,
        setFahrenheit = model::setFahrenheit,
        setAutomatic = updatesModel::setAutomatic,
        check = updatesModel::check,
        openGuide = { open(GUIDE) },
        openDownload = { open(DOWNLOAD) },
        openAuthor = { open(AUTHOR) },
    )

    private fun open(page: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, page.toUri()))
        } catch (_: ActivityNotFoundException) {
            // No browser.
        }
    }
}

/** What is deeper comes from the side the finger goes back to. */
@Composable
private fun Pages(
    page: Page,
    content: @Composable (Page) -> Unit,
) {
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    AnimatedContent(
        targetState = page,
        modifier = Modifier.background(MaterialTheme.colorScheme.background),
        transitionSpec = {
            val way = if (targetState > initialState) 1 else -1
            (slideInHorizontally(spatial) { way * it / 4 } + fadeIn(effects)) togetherWith
                (slideOutHorizontally(spatial) { -way * it / 4 } + fadeOut(effects))
        },
        label = "page",
    ) { content(it) }
}

private fun DrawingViewModel.actions(close: () -> Unit) =
    DrawingActions(
        close = close,
        paint = ::paint,
        undo = ::undo,
        clear = ::clear,
        replace = ::replace,
        toggleKept = ::toggleKept,
    )

private fun BoxViewModel.actions(
    find: (Step) -> Unit,
    openGuide: () -> Unit,
    openSettings: () -> Unit,
) = HomeActions(
    connect = { find(Step.CONNECT) },
    turnOnBluetooth = { find(Step.TURN_ON) },
    allow = { find(Step.ALLOW) },
    searchAnother = { find(Step.SEARCH) },
    cancelSearch = ::endSearch,
    retry = ::retry,
    openGuide = openGuide,
    tryDemo = ::tryDemo,
    leaveDemo = ::leaveDemo,
    openSettings = openSettings,
    setPower = ::setPower,
    show = ::show,
    playPause = ::playPause,
    next = ::next,
    previous = ::previous,
    setVolume = ::setVolume,
)

/** The time in milliseconds, which moves on as long as the application is seen. */
@Composable
private fun rememberClock(): () -> Long {
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    WhileStarted {
        while (true) {
            now.longValue = System.currentTimeMillis()
            delay(PICTURE_TIME)
        }
    }
    return now::longValue
}

@Composable
private fun WhileStarted(block: suspend () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { block() } }
}
