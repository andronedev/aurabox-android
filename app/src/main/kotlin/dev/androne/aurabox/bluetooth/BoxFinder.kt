package dev.androne.aurabox.bluetooth

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.companion.AssociationInfo
import android.companion.AssociationRequest
import android.companion.BluetoothDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.androne.aurabox.BoxViewModel
import java.util.regex.Pattern

/** Goes through the permission, the switch and the search of Android, only as far as needed. */
@Composable
internal fun rememberBoxFinder(
    bluetooth: AndroidBluetooth,
    model: BoxViewModel,
): (Step) -> Unit {
    val activity = checkNotNull(LocalActivity.current)
    var step by rememberSaveable { mutableStateOf(Step.CONNECT) }

    val choice =
        rememberLauncherForActivityResult(StartIntentSenderForResult()) { result ->
            result.data?.chosenBox()?.let { model.connect(listOf(it)) } ?: model.endSearch()
        }

    fun search() {
        model.search()
        activity.searchBox(
            onFound = { if (model.isSearching) choice.launch(IntentSenderRequest.Builder(it).build()) },
            onFailure = model::endSearch,
        )
    }

    fun proceed() {
        when (step) {
            Step.CONNECT, Step.ALLOW -> if (!model.connectPaired()) search()
            Step.SEARCH -> search()
            Step.TURN_ON -> Unit
        }
    }

    val switch =
        rememberLauncherForActivityResult(StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) proceed()
        }

    fun turnOn() {
        try {
            if (bluetooth.isOnNow) proceed() else switch.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        } catch (_: ActivityNotFoundException) {
            // This device has no Bluetooth.
        }
    }

    val permission =
        rememberLauncherForActivityResult(RequestPermission()) { isAllowed ->
            when {
                isAllowed -> {
                    model.checkPermission()
                    turnOn()
                }

                // Android asks no more: only its settings can.
                step == Step.ALLOW && !activity.canAskAgain() -> {
                    activity.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", activity.packageName, null),
                        ),
                    )
                }

                else -> {
                    model.refuse()
                }
            }
        }

    return { asked ->
        step = asked
        if (bluetooth.isAllowed) {
            turnOn()
        } else {
            permission.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }
}

private fun Activity.canAskAgain() =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        shouldShowRequestPermissionRationale(Manifest.permission.BLUETOOTH_CONNECT)

/** Android searches and shows the list itself, which needs neither the position nor the right to scan. */
private fun Activity.searchBox(
    onFound: (IntentSender) -> Unit,
    onFailure: () -> Unit,
) {
    val manager =
        getSystemService(CompanionDeviceManager::class.java)
            ?.takeIf { packageManager.hasSystemFeature(PackageManager.FEATURE_COMPANION_DEVICE_SETUP) }
    if (manager == null) {
        onFailure()
        startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        return
    }
    val filter = BluetoothDeviceFilter.Builder().setNamePattern(Pattern.compile("$BOX_NAME.*")).build()
    val callback =
        object : CompanionDeviceManager.Callback() {
            @Suppress("OVERRIDE_DEPRECATION")
            override fun onDeviceFound(chooser: IntentSender) = onFound(chooser)

            override fun onFailure(error: CharSequence?) = onFailure()
        }
    manager.associate(AssociationRequest.Builder().addDeviceFilter(filter).build(), callback, null)
}

/** The address of the box chosen in the list of Android. */
@Suppress("DEPRECATION")
private fun Intent.chosenBox(): String? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val association = getParcelableExtra<AssociationInfo>(CompanionDeviceManager.EXTRA_ASSOCIATION)
        association?.deviceMacAddress?.let { return it.toString().uppercase() }
    }
    return getParcelableExtra<BluetoothDevice>(CompanionDeviceManager.EXTRA_DEVICE)?.address
}
