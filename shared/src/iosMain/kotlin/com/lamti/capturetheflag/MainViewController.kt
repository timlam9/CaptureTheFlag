package com.lamti.capturetheflag

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import com.lamti.capturetheflag.di.initKoin
import com.lamti.capturetheflag.platform.observeAppState
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.initialize
import io.github.aakira.napier.DebugAntilog
import io.github.aakira.napier.Napier
import platform.Foundation.NSBundle
import platform.UIKit.UIViewController
import kotlin.experimental.ExperimentalNativeApi

private val hasFirebase by lazy { NSBundle.mainBundle.pathForResource("GoogleService-Info", ofType = "plist") != null }

/** Called once, before the first screen. */
@OptIn(ExperimentalNativeApi::class)
fun startApp() {
    if (Platform.isDebugBinary) Napier.base(DebugAntilog())
    if (!hasFirebase) return
    Firebase.initialize()
    observeAppState()
    initKoin()
}

fun MainViewController(): UIViewController = ComposeUIViewController {
    if (hasFirebase) App() else MissingFirebaseConfig()
}

@androidx.compose.runtime.Composable
private fun MissingFirebaseConfig() {
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            text = "GoogleService-Info.plist is missing.\n\nDownload it from the Firebase console, for the iOS app " +
                "com.lamti.capturetheflag, and put it in iosApp/iosApp.",
            textAlign = TextAlign.Center
        )
    }
}
