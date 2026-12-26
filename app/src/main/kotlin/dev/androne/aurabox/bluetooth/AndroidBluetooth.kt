package dev.androne.aurabox.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.edit
import dev.androne.aurabox.link.Transport
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import java.io.IOException
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

/** `AuraBox` with our firmware, `AuraBox-audio` with the original one. */
internal const val BOX_NAME = "AuraBox"

private val SERIAL_PORT = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

/** The phone itself gives up after about 5 seconds. */
private val CONNECTION_TIME = 12.seconds

/** The user may have to agree. */
private val PAIRING_TIME = 40.seconds

/** Everything here is asked only once [isAllowed]. */
@SuppressLint("MissingPermission")
class AndroidBluetooth(
    private val context: Context,
) : Bluetooth {
    private val adapter: BluetoothAdapter? = context.getSystemService(BluetoothManager::class.java)?.adapter

    val isOnNow get() = adapter?.isEnabled == true

    override val isOn =
        callbackFlow {
            val receiver =
                object : BroadcastReceiver() {
                    override fun onReceive(
                        context: Context,
                        intent: Intent,
                    ) {
                        trySend(isOnNow)
                    }
                }
            context.registerReceiver(receiver, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED))
            trySend(isOnNow)
            awaitClose { context.unregisterReceiver(receiver) }
        }.conflate()

    override val isAllowed
        get() =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    override fun pairedBoxes() =
        adapter
            ?.bondedDevices
            .orEmpty()
            .filter { it.name.orEmpty().startsWith(BOX_NAME) }
            .map { it.address }

    override fun isPaired(address: String) = adapter?.getRemoteDevice(address)?.bondState == BluetoothDevice.BOND_BONDED

    override suspend fun open(address: String): Transport {
        val device = adapter?.getRemoteDevice(address) ?: throw IOException("No Bluetooth")
        val socket = device.createRfcommSocketToServiceRecord(SERIAL_PORT)
        return AndroidSocket(socket).open(if (isPaired(address)) CONNECTION_TIME else PAIRING_TIME)
    }

    private class AndroidSocket(
        private val socket: BluetoothSocket,
    ) : SerialSocket {
        override val input get() = socket.inputStream
        override val output get() = socket.outputStream

        override fun connect() = socket.connect()

        override fun close() = socket.close()
    }
}

class PreferencesMemory(
    context: Context,
) : BoxMemory {
    private val preferences = context.getSharedPreferences("box", Context.MODE_PRIVATE)

    override var address: String?
        get() = preferences.getString("address", null)
        set(value) = preferences.edit { putString("address", value) }
}
