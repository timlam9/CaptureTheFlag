package com.lamti.capturetheflag

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lamti.capturetheflag.platform.ToastHost
import com.lamti.capturetheflag.platform.Toaster
import com.lamti.capturetheflag.presentation.ui.activity.MainViewModel
import com.lamti.capturetheflag.presentation.ui.game.GameRoot
import com.lamti.capturetheflag.presentation.ui.login.LoginRoot
import com.lamti.capturetheflag.presentation.ui.style.Black
import com.lamti.capturetheflag.presentation.ui.style.Blue
import com.lamti.capturetheflag.presentation.ui.style.CaptureTheFlagTheme
import com.lamti.capturetheflag.resources.Res
import com.lamti.capturetheflag.resources.ic_logo
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** The whole app, for both platforms. */
@Composable
fun App() {
    val viewModel: MainViewModel = koinViewModel()
    val toaster: Toaster = koinInject()
    val isLoggedIn by viewModel.isLoggedIn.collectAsState()

    CaptureTheFlagTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colors.background) {
            if (isLoggedIn) GameRoot(viewModel) else LoginRoot(viewModel)
            ToastHost(toaster)
        }
    }
}

@Composable
fun SplashScreen() {
    Box(
        modifier = Modifier.fillMaxSize().background(if (isSystemInDarkTheme()) Black else Blue),
        contentAlignment = Alignment.Center
    ) {
        Image(modifier = Modifier.size(160.dp), painter = painterResource(Res.drawable.ic_logo), contentDescription = null)
    }
}
