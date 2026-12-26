package dev.androne.aurabox

import androidx.lifecycle.viewModelScope
import dev.androne.aurabox.bluetooth.Bluetooth
import dev.androne.aurabox.bluetooth.BoxMemory
import dev.androne.aurabox.home.HomeState
import dev.androne.aurabox.link.Transport
import dev.androne.aurabox.link.screen.UNKNOWN_PICTURE
import dev.androne.aurabox.link.simulated.SimulatedBox
import dev.androne.aurabox.link.simulated.SimulatedTransport
import dev.androne.aurabox.protocol.Alarm
import dev.androne.aurabox.protocol.Answer
import dev.androne.aurabox.protocol.BoxState
import dev.androne.aurabox.protocol.FirmwareVersion
import dev.androne.aurabox.protocol.FrameReader
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Picture
import dev.androne.aurabox.protocol.SetAlarm
import dev.androne.aurabox.protocol.SetPower
import dev.androne.aurabox.protocol.SetView
import dev.androne.aurabox.protocol.ShowPicture
import dev.androne.aurabox.protocol.Sound
import dev.androne.aurabox.protocol.View
import dev.androne.aurabox.protocol.frame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private const val BOX = "AA:BB:CC:DD:EE:01"
private const val OTHER = "AA:BB:CC:DD:EE:02"

@OptIn(ExperimentalCoroutinesApi::class)
class BoxViewModelTest {
    private class FakeBluetooth : Bluetooth {
        override val isOn = MutableStateFlow(true)
        override var isAllowed = true
        val paired = mutableSetOf(BOX)

        /** Null for a box that does not answer. */
        var connect: (String) -> Transport? = { null }
        val calls = mutableListOf<String>()
        val open = mutableListOf<Transport>()

        override fun pairedBoxes() = paired.toList()

        override fun isPaired(address: String) = address in paired

        override suspend fun open(address: String): Transport {
            calls += address
            val transport = connect(address) ?: throw IOException("Page timeout")
            return object : Transport by transport {
                override fun close() {
                    open -= this
                    transport.close()
                }
            }.also { open += it }
        }
    }

    private class FakeMemory(
        override var address: String? = null,
    ) : BoxMemory

    /** As the original firmware does with what it does not know. */
    private class RefusingTransport : Transport {
        private val reader = FrameReader()
        private val answers = Channel<ByteArray>(Channel.UNLIMITED)
        override val incoming = answers.consumeAsFlow()

        override suspend fun write(bytes: ByteArray) {
            for (message in reader.read(bytes)) {
                answers.trySend(frame(Answer.Refused(message[0].toUByte().toInt()).toBytes()))
            }
        }

        override fun close() {
            answers.close()
        }
    }

    /** 1.0.0-beta: it refuses the version, and its state is shorter. */
    private class FirstFirmwareTransport(
        private val box: SimulatedBox,
    ) : Transport {
        private val reader = FrameReader()
        private val answers = Channel<ByteArray>(Channel.UNLIMITED)
        override val incoming = answers.consumeAsFlow()

        override suspend fun write(bytes: ByteArray) {
            for (message in reader.read(bytes)) {
                val answer =
                    when (message[0].toUByte().toInt()) {
                        0xE8 -> Answer.Refused(0xE8).toBytes()
                        0xE1 -> box.answer(message).copyOf(3 + 10)
                        else -> box.answer(message)
                    }
                answers.trySend(frame(answer))
            }
        }

        override fun close() {
            answers.close()
        }
    }

    private val dispatcher = StandardTestDispatcher()
    private val bluetooth = FakeBluetooth()
    private val memory = FakeMemory()
    private val box = SimulatedBox { dispatcher.scheduler.currentTime }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun test(block: suspend TestScope.(BoxViewModel) -> Unit) =
        runTest(dispatcher) {
            val model = BoxViewModel(bluetooth, memory, box)
            try {
                block(model)
            } finally {
                model.viewModelScope.cancel()
            }
        }

    private fun TestScope.look(model: BoxViewModel) = backgroundScope.launch { model.follow() }.also { runCurrent() }

    private val BoxViewModel.isOn get() = assertIs<HomeState.Connected>(state.value).box.isOn

    @Test
    fun `a paired box is found, then remembered`() =
        test { model ->
            look(model)
            assertEquals(HomeState.NoBox, model.state.value)
            assertTrue(bluetooth.calls.isEmpty())

            bluetooth.paired += OTHER
            bluetooth.connect = { if (it == OTHER) SimulatedTransport(box) else null }
            assertTrue(model.connectPaired())
            runCurrent()
            assertTrue(model.isOn)
            assertEquals(OTHER, memory.address)
        }

    @Test
    fun `with no paired box there is something to search`() =
        test { model ->
            bluetooth.paired.clear()
            memory.address = BOX
            look(model)
            assertFalse(model.connectPaired())
            model.search()
            runCurrent()
            assertEquals(HomeState.Searching, model.state.value)
            model.endSearch()
            runCurrent()
            assertEquals(HomeState.NoBox, model.state.value)

            model.connect(listOf(OTHER))
            advanceTimeBy(10_000)
            assertEquals(HomeState.NoBox, model.state.value, "the pairing failed")
            assertEquals(BOX, memory.address)
        }

    @Test
    fun `a lost box is called again, then the user decides`() =
        test { model ->
            memory.address = BOX
            bluetooth.connect = { SimulatedTransport(box) }
            look(model)
            assertTrue(model.isOn)

            bluetooth.open.single().close()
            advanceTimeBy(1_500)
            assertTrue(model.isOn)
            assertEquals(2, bluetooth.calls.size)

            bluetooth.connect = { null }
            bluetooth.open.single().close()
            advanceTimeBy(60_000)
            assertEquals(HomeState.Unreachable, model.state.value)
            assertEquals(4, bluetooth.calls.size)

            bluetooth.connect = { SimulatedTransport(box) }
            model.retry()
            runCurrent()
            assertTrue(model.isOn)
        }

    @Test
    fun `standby stays, and turning on connects again`() =
        test { model ->
            memory.address = BOX
            bluetooth.connect = { SimulatedTransport(box) }
            look(model)
            model.setPower(false)
            advanceTimeBy(60_000)
            assertFalse(model.isOn)
            assertEquals(Picture.BLACK, box.screen())
            assertEquals(1, bluetooth.calls.size)
            assertTrue(bluetooth.open.isEmpty())

            model.setPower(true)
            runCurrent()
            assertTrue(model.isOn)
            assertNotEquals(Picture.BLACK, box.screen())
        }

    @Test
    fun `a box switched off by its button is shown so, without waking it`() =
        test { model ->
            memory.address = BOX
            bluetooth.connect = { SimulatedTransport(box) }
            look(model)
            box.answer(SetPower(false).toBytes())
            advanceTimeBy(10_000)
            assertFalse(model.isOn)
            assertEquals(Picture.BLACK, box.screen())
        }

    @Test
    fun `the place on the box is given back soon after leaving`() =
        test { model ->
            memory.address = BOX
            bluetooth.connect = { SimulatedTransport(box) }
            val visit = look(model)
            visit.cancel()
            advanceTimeBy(3_000)
            look(model).also { assertEquals(1, bluetooth.calls.size) }.cancel()
            advanceTimeBy(6_000)
            assertTrue(bluetooth.open.isEmpty())
            look(model)
            assertTrue(model.isOn)
        }

    @Test
    fun `the original firmware is recognised and left alone`() =
        test { model ->
            memory.address = BOX
            bluetooth.connect = { RefusingTransport() }
            look(model)
            advanceTimeBy(60_000)
            assertEquals(HomeState.OriginalFirmware, model.state.value)
            assertEquals(1, bluetooth.calls.size)
            assertTrue(bluetooth.open.isEmpty())
        }

    @Test
    fun `Bluetooth and the permission come first`() =
        test { model ->
            memory.address = BOX
            bluetooth.connect = { SimulatedTransport(box) }
            bluetooth.isOn.value = false
            bluetooth.isAllowed = false
            look(model)
            assertEquals(HomeState.BluetoothOff, model.state.value)
            model.refuse()
            runCurrent()
            assertEquals(HomeState.NotAllowed, model.state.value)
            bluetooth.isAllowed = true
            model.checkPermission()
            runCurrent()
            assertEquals(HomeState.BluetoothOff, model.state.value)
            bluetooth.isOn.value = true
            runCurrent()
            assertTrue(model.isOn)
        }

    @Test
    fun `the settings are read, changed, and read again when seen`() =
        test { model ->
            memory.address = BOX
            bluetooth.connect = { SimulatedTransport(box) }
            look(model)

            fun shown() = assertIs<HomeState.Connected>(model.state.value)
            assertEquals(Alarm(7, 0, isOn = false), shown().alarm)
            assertEquals(FirmwareVersion(1, 1, 0, hasCalls = false), shown().version)

            val alarm = Alarm(6, 45, isOn = true)
            model.setAlarm(alarm)
            model.setFahrenheit(true)
            model.setSleepTimer(30)
            model.setSound(Sound.BASS_BOOST)
            model.setLamp(LedColor.RED)
            for (step in 7 downTo 2) model.setBrightness(step)
            val asked = shown()
            advanceTimeBy(1_000)
            assertEquals(asked, shown(), "the box says what was asked")
            assertEquals(BoxState.Settings(2, LedColor.RED, Sound.BASS_BOOST, has12Hours = false), asked.box.settings)
            assertEquals(View.LAMP, asked.box.view)
            assertEquals(alarm to 30, asked.alarm to asked.minutesLeft)
            assertTrue(asked.isFahrenheit)

            box.answer(SetAlarm(alarm.copy(isOn = false)).toBytes())
            advanceTimeBy(5_000)
            assertEquals(alarm, shown().alarm)
            model.lookAtSettings(true)
            runCurrent()
            assertEquals(false, shown().alarm?.isOn)
            advanceTimeBy(120_000)
            assertEquals(28, shown().minutesLeft)
        }

    @Test
    fun `the first firmware does not say its version nor its settings`() =
        test { model ->
            memory.address = BOX
            bluetooth.connect = { FirstFirmwareTransport(box) }
            look(model)
            model.setBrightness(3)
            model.setLamp(LedColor.RED)
            advanceTimeBy(10_000)
            val shown = assertIs<HomeState.Connected>(model.state.value)
            assertEquals(null, shown.version)
            assertEquals(null, shown.box.settings)
            assertEquals(View.LAMP, shown.box.view)
            assertEquals(1, bluetooth.calls.size)
        }

    @Test
    fun `a finger draws faster than the box is sent pictures`() =
        test { model ->
            memory.address = BOX
            var sent = 0
            bluetooth.connect = {
                val transport = SimulatedTransport(box)
                object : Transport by transport {
                    override suspend fun write(bytes: ByteArray) {
                        if (FrameReader().read(bytes).single()[0].toInt() == 0x44) sent++
                        transport.write(bytes)
                    }
                }
            }
            look(model)

            fun shown() = assertIs<HomeState.Connected>(model.state.value)
            val pictures = List(100) { dot -> Picture { x, y -> LedColor.entries[if (y * 10 + x <= dot) 1 else 0] } }
            for (picture in pictures) {
                model.draw(picture)
                assertEquals(picture, shown().picture)
                advanceTimeBy(10)
            }
            advanceTimeBy(5_000)
            assertEquals(pictures.last(), box.screen())
            assertEquals(pictures.last(), shown().picture, "the box says it shows a picture")
            assertTrue(sent in 9..11, "$sent pictures in a second")

            model.draw(pictures.first())
            model.show(View.FIRE)
            advanceTimeBy(5_000)
            assertEquals(null, shown().picture)
            assertEquals(View.FIRE, shown().box.view)
        }

    @Test
    fun `a picture is told from the rain, and from one of another device`() =
        test { model ->
            memory.address = BOX
            bluetooth.connect = { SimulatedTransport(box) }
            look(model)

            fun shown() = assertIs<HomeState.Connected>(model.state.value).picture
            val picture = Picture { _, _ -> LedColor.RED }
            model.show(View.RAIN)
            advanceTimeBy(5_000)
            assertEquals(null, shown())
            model.draw(picture)
            advanceTimeBy(5_000)
            assertEquals(picture, shown())

            box.answer(SetView(View.CLOCK).toBytes())
            advanceTimeBy(5_000)
            assertEquals(null, shown())
            box.answer(ShowPicture(picture).toBytes())
            advanceTimeBy(5_000)
            assertEquals(UNKNOWN_PICTURE, shown())
        }

    @Test
    fun `the demo is chosen, said and left`() =
        test { model ->
            look(model)
            model.tryDemo()
            runCurrent()
            assertTrue(assertIs<HomeState.Connected>(model.state.value).isDemo)
            assertTrue(bluetooth.calls.isEmpty())
            model.leaveDemo()
            runCurrent()
            assertEquals(HomeState.NoBox, model.state.value)
        }
}
