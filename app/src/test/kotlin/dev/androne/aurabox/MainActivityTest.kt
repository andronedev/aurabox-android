package dev.androne.aurabox

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.core.content.edit
import dev.androne.aurabox.updates.PreferencesUpdatesMemory
import org.junit.Rule
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test
import kotlin.test.assertContentEquals

/** Runs as Android 35, the last one simulated with Java 17. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-420dpi")
class MainActivityTest {
    /** The tests ask nothing to GitHub. */
    @get:Rule(order = 0)
    val offline =
        object : ExternalResource() {
            override fun before() =
                RuntimeEnvironment
                    .getApplication()
                    .getSharedPreferences(PreferencesUpdatesMemory.NAME, Context.MODE_PRIVATE)
                    .edit { putBoolean(PreferencesUpdatesMemory.AUTOMATIC, false) }
        }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun screen(view: String) = compose.onNodeWithContentDescription("Screen of the box: $view")

    @Test
    fun `a tap and a finger go through the views`() {
        compose.onNodeWithText("Try the demo").performClick()
        screen("Clock").performClick()
        screen("Temperature").performTouchInput { swipeLeft() }
        screen("Lamp").performTouchInput { swipeRight() }
        screen("Temperature").performTouchInput { swipeRight() }
        screen("Clock").performTouchInput { swipeRight() }
        screen("Song").assertIsDisplayed()
    }

    @Test
    fun `it plays, sleeps and wakes`() {
        compose.onNodeWithText("Try the demo").performClick()
        compose.onNodeWithContentDescription("Play").performClick().assertIsOn()
        compose.onNodeWithContentDescription("Standby").performClick()
        compose.onNodeWithText("Turn on").performClick()
        screen("Clock").assertIsDisplayed()
    }

    @Test
    fun `the demo can be left`() {
        compose.onNodeWithText("Try the demo").performClick()
        compose.onNodeWithText("Demo").performClick()
        compose.onNodeWithText("No box").assertIsDisplayed()
    }

    @Test
    fun `the settings change the box and close`() {
        compose.onNodeWithText("Try the demo").performClick()
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithContentDescription("Fire").performClick().assertIsSelected()
        compose.onNodeWithText("30").performScrollTo().performClick()
        compose.onNodeWithText("30 min").assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        screen("Fire").assertIsDisplayed()
    }

    @Test
    fun `a drawing goes to the box and back home`() {
        compose.onNodeWithText("Try the demo").performClick()
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithContentDescription("Drawing").performClick()
        compose.onNodeWithContentDescription("Red").performClick()
        screen("Drawing").performTouchInput {
            down(center)
            moveBy(Offset(width / 4f, height / 4f))
            up()
        }
        compose.onNodeWithContentDescription("Keep").performClick().assertIsOn()
        compose.onNodeWithContentDescription("Kept drawing 1").assertIsSelected()
        compose.onNodeWithContentDescription("Undo").performClick()
        compose
            .onNodeWithContentDescription("Kept drawing 1")
            .assertIsNotSelected()
            .performClick()
            .assertIsSelected()
        repeat(2) { compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() } }
        compose.waitForIdle()
        screen("Drawing").performTouchInput { swipeLeft() }
        screen("Clock").assertIsDisplayed()
    }

    @Test
    @Suppress("DEPRECATION")
    fun `a refused permission is said`() {
        compose.onNodeWithText("Connect").performClick()
        compose.waitForIdle()
        val asked = shadowOf(compose.activity).lastRequestedPermission
        assertContentEquals(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), asked.requestedPermissions)
        compose.runOnUiThread {
            compose.activity.onRequestPermissionsResult(
                asked.requestCode,
                asked.requestedPermissions,
                intArrayOf(PackageManager.PERMISSION_DENIED),
            )
        }
        compose.onNodeWithText("Not allowed").assertIsDisplayed()
    }

    @Test
    fun `without a paired box, Android searches`() {
        val activity = compose.activity
        shadowOf(activity.application).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT)
        shadowOf(activity.getSystemService(BluetoothManager::class.java).adapter).setEnabled(true)
        activity.sendBroadcast(Intent(BluetoothAdapter.ACTION_STATE_CHANGED))
        shadowOf(activity.packageManager).setSystemFeature(PackageManager.FEATURE_COMPANION_DEVICE_SETUP, true)

        compose.onNodeWithText("Connect").performClick()
        compose.onNodeWithText("Searching").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("No box").assertIsDisplayed()
    }
}
