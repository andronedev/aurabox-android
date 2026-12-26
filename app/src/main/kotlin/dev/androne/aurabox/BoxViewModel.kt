package dev.androne.aurabox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.androne.aurabox.bluetooth.Bluetooth
import dev.androne.aurabox.bluetooth.BoxMemory
import dev.androne.aurabox.home.HomeState
import dev.androne.aurabox.link.BoxLink
import dev.androne.aurabox.link.LinkException
import dev.androne.aurabox.link.Transport
import dev.androne.aurabox.link.screen.UNKNOWN_PICTURE
import dev.androne.aurabox.link.simulated.SimulatedBox
import dev.androne.aurabox.link.simulated.SimulatedTransport
import dev.androne.aurabox.protocol.Alarm
import dev.androne.aurabox.protocol.BoxState
import dev.androne.aurabox.protocol.Command
import dev.androne.aurabox.protocol.FirmwareVersion
import dev.androne.aurabox.protocol.GetAlarm
import dev.androne.aurabox.protocol.GetFahrenheit
import dev.androne.aurabox.protocol.GetSleepTimer
import dev.androne.aurabox.protocol.GetState
import dev.androne.aurabox.protocol.GetVersion
import dev.androne.aurabox.protocol.GetView
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Next
import dev.androne.aurabox.protocol.Order
import dev.androne.aurabox.protocol.Picture
import dev.androne.aurabox.protocol.PlayPause
import dev.androne.aurabox.protocol.Previous
import dev.androne.aurabox.protocol.SetAlarm
import dev.androne.aurabox.protocol.SetBrightness
import dev.androne.aurabox.protocol.SetClock
import dev.androne.aurabox.protocol.SetFahrenheit
import dev.androne.aurabox.protocol.SetLamp
import dev.androne.aurabox.protocol.SetPower
import dev.androne.aurabox.protocol.SetSleepTimer
import dev.androne.aurabox.protocol.SetSound
import dev.androne.aurabox.protocol.SetView
import dev.androne.aurabox.protocol.SetVolume
import dev.androne.aurabox.protocol.ShowPicture
import dev.androne.aurabox.protocol.Sound
import dev.androne.aurabox.protocol.View
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.time.LocalDateTime
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The box has buttons: what it is asked is not all that changes it. */
private val REFRESH_TIME = 2.seconds

/** The box has two places only. Turning the phone or a dialog of Android must not lose ours. */
private val LEAVING_TIME = 5.seconds

/** To call a box that is away takes the air from the music: the user asks for more. */
private const val TRIES = 2
private val TRY_PAUSE = 1.seconds

/** A box silent this many times in a row is taken for lost. */
private const val SILENCES = 3

/** Between two pictures drawn live: the music goes through the same air. */
private val DRAWING_PAUSE = 100.milliseconds

/** Keeps the box connected while the application is seen, and speaks to it. */
class BoxViewModel(
    private val bluetooth: Bluetooth,
    private val memory: BoxMemory,
    private val demoBox: SimulatedBox,
) : ViewModel() {
    private sealed interface Goal {
        /** The box of last time. */
        data object Known : Goal

        /** The first of these that answers. */
        data class Boxes(
            val addresses: List<String>,
        ) : Goal

        data object Search : Goal

        data object Demo : Goal

        /** The user refused the permission. */
        data object Refused : Goal
    }

    /** Another [number] starts again. */
    private data class Wish(
        val goal: Goal,
        val number: Int = 0,
    )

    private data class Situation(
        val isSeen: Boolean,
        val isOn: Boolean,
        val isAllowed: Boolean,
        val wish: Wish,
    )

    private class Session(
        val link: BoxLink,
        val version: FirmwareVersion?,
        val isDemo: Boolean,
    ) {
        /** Null when they are to be read again. */
        var extras: Extras? = null
    }

    /** What the box says apart from its state, each null when it does not. */
    private class Extras(
        val isFahrenheit: Boolean?,
        val alarm: Alarm?,
        val minutesLeft: Int?,
    )

    private enum class End { LOST, SILENT, ORIGINAL_FIRMWARE }

    private val isSeen = MutableStateFlow(false)
    private val isAllowed = MutableStateFlow(bluetooth.isAllowed)
    private val wish = MutableStateFlow(Wish(Goal.Known))

    private var session: Session? = null

    /** Standby makes the box hang up. It stays so until asked otherwise. */
    private var isAsleep = false

    /** To switch the box on as soon as it is connected. */
    private var wakes = false

    private val volumeDial = Dial()
    private val brightnessDial = Dial()

    /** The last picture sent, until the box is known to show something else. */
    private var drawn: Picture? = null

    /** The picture to send next: only the last one counts. */
    private var nextPicture: Picture? = null
    private var isDrawing = false

    /** The settings are seen: the buttons of the box change them too. */
    private var isInSettings = false

    /** Orders the box did not answer yet. Until it does, its state is late on what was asked. */
    private var pending = 0
    private var asked = 0

    private val mutableState =
        MutableStateFlow(if (memory.address == null) HomeState.NoBox else HomeState.Connecting)
    val state: StateFlow<HomeState> = mutableState.asStateFlow()

    val isSearching get() = wish.value.goal == Goal.Search

    init {
        @OptIn(ExperimentalCoroutinesApi::class)
        val isHere =
            isSeen
                .transformLatest { seen ->
                    if (!seen) delay(LEAVING_TIME)
                    emit(seen)
                }.distinctUntilChanged()
        viewModelScope.launch {
            combine(isHere, bluetooth.isOn.distinctUntilChanged(), isAllowed, wish, ::Situation).collectLatest(::live)
        }
    }

    /** The application is seen until this is cancelled. */
    suspend fun follow() {
        checkPermission()
        isSeen.value = true
        try {
            awaitCancellation()
        } finally {
            isSeen.value = false
        }
    }

    fun checkPermission() {
        isAllowed.value = bluetooth.isAllowed
    }

    /** False when this phone is paired with no box. */
    fun connectPaired(): Boolean {
        val boxes = listOfNotNull(memory.address).filter(bluetooth::isPaired).ifEmpty { bluetooth.pairedBoxes() }
        if (boxes.isNotEmpty()) connect(boxes)
        return boxes.isNotEmpty()
    }

    fun connect(addresses: List<String>) = want(Goal.Boxes(addresses))

    fun retry() = want(wish.value.goal)

    fun search() = want(Goal.Search)

    fun endSearch() {
        if (isSearching) want(Goal.Known)
    }

    fun refuse() = want(Goal.Refused)

    fun tryDemo() = want(Goal.Demo)

    fun leaveDemo() = want(Goal.Known)

    private fun want(goal: Goal) = wish.update { Wish(goal, it.number + 1) }

    private suspend fun live(situation: Situation) {
        isAsleep = false
        val goal = situation.wish.goal
        val boxes = if (goal is Goal.Boxes) goal.addresses else listOfNotNull(memory.address)
        when {
            !situation.isSeen -> wakes = false
            goal == Goal.Demo -> stay(isDemo = true) { SimulatedTransport(demoBox) }
            goal == Goal.Refused && !situation.isAllowed -> become(HomeState.NotAllowed)
            goal != Goal.Search && boxes.isEmpty() -> become(HomeState.NoBox)
            !situation.isOn -> become(HomeState.BluetoothOff)
            !situation.isAllowed -> become(HomeState.NotAllowed)
            goal == Goal.Search -> become(HomeState.Searching)
            goal !is Goal.Boxes && boxes.none(bluetooth::isPaired) -> become(HomeState.NoBox)
            else -> reach(boxes)
        }
    }

    private fun become(state: HomeState) {
        mutableState.value = state
    }

    private suspend fun reach(boxes: List<String>) {
        become(HomeState.Connecting)
        stay(isDemo = false) {
            val order = boxes.sortedByDescending { it == memory.address }
            order.firstNotNullOfOrNull { address -> open(address)?.also { memory.address = address } }
        }
        val isLost = state.value == HomeState.Connecting
        if (isLost) become(if (boxes.any(bluetooth::isPaired)) HomeState.Unreachable else HomeState.NoBox)
    }

    private suspend fun open(address: String): Transport? =
        try {
            bluetooth.open(address)
        } catch (_: IOException) {
            null
        }

    /** Connects again and again, until the box sleeps or does not answer. */
    private suspend fun stay(
        isDemo: Boolean,
        open: suspend () -> Transport?,
    ) {
        var failures = 0
        while (true) {
            when (open()?.let { talk(it, isDemo) }) {
                End.LOST -> failures = 0
                End.ORIGINAL_FIRMWARE -> return become(HomeState.OriginalFirmware)
                End.SILENT, null -> failures++
            }
            if (isAsleep) return
            become(HomeState.Connecting)
            if (failures == TRIES) return
            delay(TRY_PAUSE)
        }
    }

    /** Returns when the connection ends. */
    private suspend fun talk(
        transport: Transport,
        isDemo: Boolean,
    ): End =
        coroutineScope {
            val link = BoxLink(transport, this)
            try {
                link.send(GetState)
                if (wakes) link.send(SetPower(true))
                wakes = false
                link.send(SetClock(LocalDateTime.now()))
                session = Session(link, link.sendOrNull(GetVersion), isDemo)
                refreshUntilLost(link)
                End.LOST
            } catch (_: LinkException.Refused) {
                End.ORIGINAL_FIRMWARE
            } catch (_: LinkException) {
                End.SILENT
            } finally {
                session = null
                link.close()
            }
        }

    private suspend fun refreshUntilLost(link: BoxLink) {
        var silences = 0
        while (silences < SILENCES) {
            if (refresh()) silences = 0 else silences++
            if (withTimeoutOrNull(REFRESH_TIME) { link.isOpen.first { !it } } != null) return
        }
    }

    fun setPower(isOn: Boolean) {
        isAsleep = !isOn
        if (isOn && session == null) {
            wakes = true
            return retry()
        }
        if (!isOn) expect { it.copy(isOn = false, isPlaying = false) }
        order(SetPower(isOn))
    }

    fun show(view: View) {
        leavePicture()
        expect { it.copy(view = view) }
        order(SetView(view))
    }

    /** As often as a finger moves: the box gets what it can follow, and always the last one. */
    fun draw(picture: Picture) {
        drawn = picture
        nextPicture = picture
        foresee { it.copy(picture = picture) }
        if (isDrawing) return
        isDrawing = true
        whilePending {
            while (true) {
                post(ShowPicture((nextPicture ?: break).also { nextPicture = null }))
                delay(DRAWING_PAUSE)
            }
            isDrawing = false
        }
    }

    private fun leavePicture() {
        drawn = null
        nextPicture = null
        foresee { it.copy(picture = null) }
    }

    fun playPause() = order(PlayPause)

    fun next() = order(Next)

    fun previous() = order(Previous)

    fun setVolume(step: Int) {
        expect { it.copy(volume = step * BoxState.FULL_VOLUME / SetVolume.STEPS) }
        volumeDial.turn(SetVolume(step))
    }

    fun setBrightness(step: Int) {
        expectSetting { it.copy(brightness = step) }
        brightnessDial.turn(SetBrightness.ofStep(step))
    }

    fun setLamp(color: LedColor) {
        leavePicture()
        expect { it.copy(view = View.LAMP) }
        expectSetting { it.copy(lamp = color) }
        order(SetLamp(color))
    }

    fun setSound(sound: Sound) {
        expectSetting { it.copy(sound = sound) }
        order(SetSound(sound))
    }

    fun setAlarm(alarm: Alarm) = orderExtra(SetAlarm(alarm)) { it.copy(alarm = alarm) }

    /** Never with 0. */
    fun setSleepTimer(minutes: Int) = orderExtra(SetSleepTimer(minutes)) { it.copy(minutesLeft = minutes) }

    fun setFahrenheit(isFahrenheit: Boolean) =
        orderExtra(SetFahrenheit(isFahrenheit)) { it.copy(isFahrenheit = isFahrenheit) }

    fun lookAtSettings(isLooking: Boolean) {
        isInSettings = isLooking
        if (isLooking) viewModelScope.launch { refresh() }
    }

    /** Only the last order counts when a finger goes faster than the box. */
    private inner class Dial {
        private var next: Order? = null
        private var isTurning = false

        fun turn(order: Order) {
            next = order
            if (isTurning) return
            isTurning = true
            whilePending {
                while (true) ask((next ?: break).also { next = null })
                isTurning = false
            }
        }
    }

    /** What the box is about to say, shown before it does. */
    private fun expect(change: (BoxState) -> BoxState) = foresee { it.copy(box = change(it.box)) }

    /** What the box does not say stays unknown, even once asked. */
    private fun expectSetting(change: (BoxState.Settings) -> BoxState.Settings) =
        expect { it.copy(settings = it.settings?.let(change)) }

    private fun orderExtra(
        order: Order,
        change: (HomeState.Connected) -> HomeState.Connected,
    ) {
        foresee(change)
        whilePending {
            ask(order)
            session?.extras = null
        }
    }

    private fun foresee(change: (HomeState.Connected) -> HomeState.Connected) =
        mutableState.update { if (it is HomeState.Connected) change(it) else it }

    private fun order(order: Order) = whilePending { ask(order) }

    private fun whilePending(block: suspend () -> Unit) {
        pending++
        asked++
        viewModelScope.launch {
            block()
            pending--
            refresh()
        }
    }

    /** What the box refuses changes nothing, and its state says so. */
    private suspend fun ask(order: Order) {
        try {
            session?.link?.send(order)
        } catch (_: LinkException) {
        }
    }

    private suspend fun post(order: Order) {
        try {
            session?.link?.post(order)
        } catch (_: LinkException) {
        }
    }

    /** False when the box said nothing. */
    private suspend fun refresh(): Boolean {
        val session = session ?: return false
        val before = asked
        val box: BoxState
        val view: Int?
        val extras: Extras
        try {
            box = session.link.send(GetState)
            view = session.link.sendOrNull(GetView)
            extras = session.extras?.takeUnless { isInSettings } ?: session.link.readExtras()
        } catch (_: LinkException) {
            return false
        }
        if (pending == 0 && asked == before && session == this.session) {
            isAsleep = isAsleep && !box.isOn
            session.extras = extras
            val picture = shownPicture(box, view)
            drawn = picture?.takeIf { it == drawn }
            become(
                HomeState.Connected(
                    box = box,
                    isFahrenheit = extras.isFahrenheit == true,
                    isDemo = session.isDemo,
                    alarm = extras.alarm,
                    minutesLeft = extras.minutesLeft,
                    version = session.version,
                    picture = picture,
                ),
            )
        }
        return true
    }

    /** Null for a view. The number of a picture is also that of the rain, but the state ignores pictures. */
    private fun shownPicture(
        box: BoxState,
        view: Int?,
    ): Picture? =
        when {
            view != GetView.PICTURE -> null
            box.view == View.RAIN -> drawn
            else -> drawn ?: UNKNOWN_PICTURE
        }

    private suspend fun BoxLink.readExtras() =
        Extras(sendOrNull(GetFahrenheit), sendOrNull(GetAlarm), sendOrNull(GetSleepTimer))

    /** Null when the box does not know the command. */
    private suspend fun <T> BoxLink.sendOrNull(command: Command<T>): T? =
        try {
            send(command)
        } catch (_: LinkException.Refused) {
            null
        } catch (_: LinkException.Unreadable) {
            null
        }
}
