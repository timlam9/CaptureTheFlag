package com.lamti.capturetheflag.platform

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.core.app.ActivityCompat
import androidx.core.content.edit
import com.lamti.capturetheflag.data.location.service.hasPermission
import com.lamti.capturetheflag.data.location.service.isLocationEnabled

private const val PREFERENCES = "permissions"
private const val NOTIFICATIONS_ASKED = "notifications_asked"

@Composable
actual fun rememberLocationAccess(onGranted: () -> Unit): LocationAccess {
    val activity = checkNotNull(LocalActivity.current)
    val currentOnGranted by rememberUpdatedState(onGranted)
    val background = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val (canOpenSettings, setCanOpenSettings) = remember { mutableStateOf(false) }
    val location = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        when {
            activity.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) -> {
                currentOnGranted()
                activity.askForBackgroundLocation { background.launch(it) }
            }
            // Android doesn't ask any more. Only its settings can change the answer.
            canOpenSettings && !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION) ->
                activity.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null))
                )
        }
    }

    return remember(activity) {
        object : LocationAccess {

            override fun isLocationOn() =
                activity.isLocationEnabled() && activity.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)

            override fun request(canOpenSettings: Boolean) {
                setCanOpenSettings(canOpenSettings)
                if (!activity.isLocationEnabled()) activity.askForGps()
                else location.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            }

            /** The game's alerts need it since Android 13. It is asked once. */
            override fun requestNotifications() {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
                if (activity.hasPermission(Manifest.permission.POST_NOTIFICATIONS)) return
                val preferences = activity.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                if (preferences.getBoolean(NOTIFICATIONS_ASKED, false)) return

                preferences.edit { putBoolean(NOTIFICATIONS_ASKED, true) }
                notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

private fun Activity.askForGps() {
    AlertDialog.Builder(this)
        .setTitle("GPS enable")
        .setMessage("Please turn on GPS")
        .setPositiveButton(android.R.string.ok) { _, _ -> startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
        .show()
}

/** The geofences of the flags only work with it. */
private fun Activity.askForBackgroundLocation(launch: (String) -> Unit) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
    if (hasPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) return
    AlertDialog.Builder(this)
        .setTitle("Background Permission")
        .setMessage(
            "Capture The Flag uses your location also when the app is closed or not in use, " +
                "to tell you when you reach a flag or an opponent during a game. " +
                "'All the time' background location permission is needed."
        )
        .setPositiveButton("Yes") { _, _ -> launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION) }
        .setNegativeButton("No", null)
        .show()
}
