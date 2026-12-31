package com.lamti.capturetheflag.presentation.ui.login

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.compose.rememberNavController
import com.lamti.capturetheflag.domain.player.SocialLoginResult
import com.lamti.capturetheflag.platform.Toaster
import com.lamti.capturetheflag.platform.rememberLocationAccess
import com.lamti.capturetheflag.presentation.ui.activity.MainViewModel
import com.lamti.capturetheflag.presentation.ui.login.components.LoginAndRegistration
import com.lamti.capturetheflag.presentation.ui.login.components.navigateToScreen
import com.lamti.capturetheflag.resources.Res
import com.lamti.capturetheflag.resources.social_login_failed
import com.lamti.capturetheflag.resources.social_login_other
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private const val WRONG_CREDENTIALS = "Email and password doesn't match"

/** The introduction, the login and the registration. */
@Composable
fun LoginRoot(viewModel: MainViewModel) {
    val toaster: Toaster = koinInject()
    val navController = rememberNavController()
    val otherLogin = stringResource(Res.string.social_login_other)
    val loginFailed = stringResource(Res.string.social_login_failed)
    val isLoading by viewModel.isLoading.collectAsState()
    val hasPermissions by viewModel.hasPermissions.collectAsState(initial = false)
    val initialScreen by viewModel.initialLoginScreen.collectAsState(initial = null)
    var next by remember { mutableStateOf(0) }
    val locationAccess = rememberLocationAccess(
        onGranted = {
            viewModel.onPermissionsGranted()
            toaster.show("Location permissions are granted!")
        }
    )
    // The first screen is saved on the phone. It only counts when the login opens.
    val startScreen = remember(initialScreen != null) { initialScreen } ?: return

    LoginAndRegistration(
        navController = navController,
        initialScreen = startScreen,
        next = next,
        hasPermissions = hasPermissions,
        onOnboardingStartButtonClicked = {
            if (hasPermissions) {
                navController.popBackStack()
                navController.navigateToScreen("intro_screen")
                viewModel.onOnboardingFinished()
            } else {
                toaster.show("Location permissions are required in order to continue.")
            }
        },
        onPermissionsOkClicked = { if (hasPermissions) next++ else locationAccess.request(canOpenSettings = true) },
        isLoading = isLoading,
        socialProviders = viewModel.socialProviders,
        onSocialLoginClicked = { provider ->
            viewModel.loginWith(provider) { result ->
                when (result) {
                    SocialLoginResult.OtherLogin -> toaster.show(otherLogin)
                    SocialLoginResult.Failed -> toaster.show(loginFailed)
                    SocialLoginResult.Cancelled, SocialLoginResult.LoggedIn -> Unit
                }
            }
        },
        onLoginClicked = { viewModel.login(it) { toaster.show(WRONG_CREDENTIALS) } },
        onRegisterClicked = { viewModel.register(it) { toaster.show(WRONG_CREDENTIALS) } }
    )
}
