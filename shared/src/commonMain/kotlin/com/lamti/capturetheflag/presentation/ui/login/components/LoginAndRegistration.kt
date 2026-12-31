package com.lamti.capturetheflag.presentation.ui.login.components

import com.lamti.capturetheflag.presentation.ui.components.composables.common.safePadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.lamti.capturetheflag.data.authentication.SocialProvider
import com.lamti.capturetheflag.presentation.ui.components.composables.common.PortraitWidth
import com.lamti.capturetheflag.presentation.ui.login.screens.IntroScreen
import com.lamti.capturetheflag.presentation.ui.login.screens.LoginScreen
import com.lamti.capturetheflag.presentation.ui.login.screens.OnboardingScreen
import com.lamti.capturetheflag.presentation.ui.login.screens.RegisterScreen

@Composable
fun LoginAndRegistration(
    navController: NavHostController,
    initialScreen: String,
    hasPermissions: Boolean,
    next: Int,
    onOnboardingStartButtonClicked: () -> Unit,
    onPermissionsOkClicked: () -> Unit,
    isLoading: Boolean,
    socialProviders: List<SocialProvider>,
    onSocialLoginClicked: (SocialProvider) -> Unit,
    onLoginClicked: (LoginData) -> Unit,
    onRegisterClicked: (RegisterData) -> Unit
) {
    NavHost(
        navController = navController,
        startDestination = initialScreen,
        builder = {
            composable(
                route = "onboarding_screen",
                content = {
                    OnboardingScreen(
                        hasPermissions = hasPermissions,
                        next = next,
                        onStartButtonClicked = onOnboardingStartButtonClicked,
                        onPermissionsOkClicked = onPermissionsOkClicked
                    )
                }
            )
            composable(
                route = "intro_screen",
                content = {
                    PortraitWidth(Modifier.safePadding()) {
                        IntroScreen(
                            onSignInClicked = { navController.navigateToScreen("login_screen") },
                            onRegisterClicked = { navController.navigateToScreen("register_screen") }
                        )
                    }
                }
            )
            composable(
                route = "login_screen",
                content = {
                    PortraitWidth(Modifier.safePadding()) {
                        LoginScreen(
                            isLoading = isLoading,
                            socialProviders = socialProviders,
                            onSocialLoginClicked = onSocialLoginClicked,
                            onSignInClicked = onLoginClicked
                        )
                    }
                }
            )
            composable(
                route = "register_screen",
                content = {
                    PortraitWidth(Modifier.safePadding()) {
                        RegisterScreen(
                            isLoading = isLoading,
                            socialProviders = socialProviders,
                            onSocialLoginClicked = onSocialLoginClicked,
                            onSignUpClicked = onRegisterClicked
                        )
                    }
                }
            )
        }
    )
}

fun NavController.navigateToScreen(route: String) {
    navigate(route) {
        popUpTo(graph.startDestinationId)
        launchSingleTop = true
    }
}

data class LoginData(
    val email: String,
    val password: String,
    val isLoading: Boolean = false,
    val error: String? = null
)

data class RegisterData(
    val email: String,
    val password: String,
    val username: String
)
