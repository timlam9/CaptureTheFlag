package com.lamti.capturetheflag.platform

import android.Manifest
import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.google.ar.core.ArCoreApk
import com.google.ar.core.exceptions.UnavailableException
import com.lamti.capturetheflag.data.location.service.hasPermission
import com.lamti.capturetheflag.domain.LatLng
import com.lamti.capturetheflag.domain.player.Team
import com.lamti.capturetheflag.presentation.ar.ArCameraView
import com.lamti.capturetheflag.presentation.ui.fragments.ar.ArMode

@Composable
actual fun ArCamera(
    modifier: Modifier,
    mode: ArMode,
    flagTeam: Team,
    flagToFind: String,
    flagPosition: LatLng,
    playerPosition: LatLng,
    clearedFlags: Int,
    listener: ArCameraListener
) {
    val activity = checkNotNull(LocalActivity.current)
    var hasPermission by remember { mutableStateOf(activity.hasPermission(Manifest.permission.CAMERA)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
        if (!it) listener.onMessage("Camera permission is needed to see the flags")
    }
    val view = remember { ArCameraView(activity, mode, flagTeam, flagToFind, listener) }
    var isInstallRequested by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { if (!hasPermission) launcher.launch(Manifest.permission.CAMERA) }
    LaunchedEffect(clearedFlags) { if (clearedFlags > 0) view.clearFlag() }
    DisposableEffect(view) { onDispose { view.close() } }
    LifecycleResumeEffect(hasPermission) {
        if (hasPermission && activity.isArCoreInstalled(isInstallRequested, listener) { isInstallRequested = true }) view.resume()
        onPauseOrDispose { view.pause() }
    }
    AndroidView(modifier = modifier, factory = { view })
}

/** Google Play installs it on top of the app, which resumes again afterwards. */
private fun Activity.isArCoreInstalled(isRequested: Boolean, listener: ArCameraListener, onRequested: () -> Unit): Boolean = try {
    when (ArCoreApk.getInstance().requestInstall(this, !isRequested)) {
        ArCoreApk.InstallStatus.INSTALL_REQUESTED -> {
            onRequested()
            false
        }
        else -> true
    }
} catch (e: UnavailableException) {
    listener.onMessage("Please install Google Play Services for AR")
    false
}
