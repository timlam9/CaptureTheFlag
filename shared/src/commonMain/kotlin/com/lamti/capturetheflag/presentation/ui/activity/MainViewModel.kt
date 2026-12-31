package com.lamti.capturetheflag.presentation.ui.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lamti.capturetheflag.data.authentication.AuthenticationRepository
import com.lamti.capturetheflag.data.authentication.SocialLogin
import com.lamti.capturetheflag.data.authentication.SocialProvider
import com.lamti.capturetheflag.domain.FirestoreRepository
import com.lamti.capturetheflag.domain.GameEngine
import com.lamti.capturetheflag.domain.game.ProgressState
import com.lamti.capturetheflag.domain.player.SocialLoginResult
import com.lamti.capturetheflag.platform.BackgroundGame
import com.lamti.capturetheflag.presentation.ui.DatastoreHelper
import com.lamti.capturetheflag.presentation.ui.login.components.LoginData
import com.lamti.capturetheflag.presentation.ui.login.components.RegisterData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Whether the player is logged in, and the game that runs in the background while one is on. */
class MainViewModel(
    authenticationRepository: AuthenticationRepository,
    private val firestoreRepository: FirestoreRepository,
    private val dataStore: DatastoreHelper,
    socialLogin: SocialLogin,
    gameEngine: GameEngine,
    backgroundGame: BackgroundGame
) : ViewModel() {

    private val _isLoggedIn = MutableStateFlow(authenticationRepository.getCurrentUser() != null)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val stayInSplashScreen: StateFlow<Boolean> = gameEngine.stayInSplashScreen
    val initialLoginScreen = dataStore.initialScreen
    val hasPermissions = dataStore.hasPreferences
    val socialProviders: List<SocialProvider> = socialLogin.providers

    init {
        // Someone who deleted the account on the web page or on another phone would wait for the profile forever.
        if (_isLoggedIn.value) viewModelScope.launch {
            if (firestoreRepository.hasPlayer() == false) {
                gameEngine.logout()
                onLoggedOut()
            }
        }
        viewModelScope.launch {
            combine(gameEngine.game, gameEngine.player) { game, player ->
                // The last game stays in memory after the player leaves it.
                game.gameState.state.takeIf { game.gameID.isNotBlank() && player.gameDetails?.gameID == game.gameID }
            }.distinctUntilChanged().collect { state ->
                if (state == ProgressState.Started) backgroundGame.start()
                else backgroundGame.stop(isGameOver = state == ProgressState.Ended)
            }
        }
    }

    fun onPermissionsGranted() = viewModelScope.launch { dataStore.saveHasPreferences(true) }

    fun onOnboardingFinished() = viewModelScope.launch { dataStore.saveInitialScreen("intro_screen") }

    fun login(data: LoginData, onFailed: () -> Unit) =
        enter(onFailed) { firestoreRepository.loginUser(data.email, data.password) }

    fun register(data: RegisterData, onFailed: () -> Unit) =
        enter(onFailed) { firestoreRepository.registerUser(data.email, data.password, data.username) }

    fun loginWith(provider: SocialProvider, onFailed: (SocialLoginResult) -> Unit) {
        var result = SocialLoginResult.Failed
        enter(onFailed = { onFailed(result) }) {
            result = firestoreRepository.loginWith(provider)
            result == SocialLoginResult.LoggedIn
        }
    }

    fun onLoggedOut() {
        _isLoggedIn.value = false
    }

    private fun enter(onFailed: () -> Unit, action: suspend () -> Boolean) {
        if (_isLoading.value) return
        _isLoading.value = true
        viewModelScope.launch {
            try {
                if (action()) _isLoggedIn.value = true else onFailed()
            } finally {
                _isLoading.value = false
            }
        }
    }
}
