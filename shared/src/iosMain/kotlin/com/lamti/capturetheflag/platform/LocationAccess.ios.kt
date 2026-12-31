package com.lamti.capturetheflag.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.NSObject

@Composable
actual fun rememberLocationAccess(onGranted: () -> Unit): LocationAccess {
    val currentOnGranted by rememberUpdatedState(onGranted)
    return remember { IosLocationAccess { currentOnGranted() } }
}

private class IosLocationAccess(private val onGranted: () -> Unit) : LocationAccess {

    private var isRequested = false

    private val delegate = object : NSObject(), CLLocationManagerDelegateProtocol {
        override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
            // iOS also calls it once at the start, with the answer that it already had.
            if (isRequested && isGranted()) {
                isRequested = false
                onGranted()
            }
        }
    }
    private val manager: CLLocationManager = CLLocationManager().also { it.delegate = delegate }

    override fun isLocationOn(): Boolean = isGranted()

    override fun request(canOpenSettings: Boolean) {
        when {
            isGranted() -> onGranted()
            manager.authorizationStatus == kCLAuthorizationStatusNotDetermined -> {
                isRequested = true
                manager.requestWhenInUseAuthorization()
            }
            canOpenSettings -> {
                isRequested = true
                NSURL.URLWithString(UIApplicationOpenSettingsURLString)?.let {
                    UIApplication.sharedApplication.openURL(it, options = emptyMap<Any?, Any>(), completionHandler = null)
                }
            }
        }
    }

    /** iOS asks the player only the first time. */
    override fun requestNotifications() = UNUserNotificationCenter.currentNotificationCenter()
        .requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { _, _ -> }

    // With the phone's location services off, the status is denied for every app.
    private fun isGranted(): Boolean = manager.authorizationStatus.let {
        it == kCLAuthorizationStatusAuthorizedWhenInUse || it == kCLAuthorizationStatusAuthorizedAlways
    }
}
