package com.lamti.capturetheflag.presentation.ui.fragments.maps

import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import com.lamti.capturetheflag.domain.player.AccountDeletion
import com.lamti.capturetheflag.domain.FirestoreRepository
import com.lamti.capturetheflag.domain.FlagPlacer
import com.lamti.capturetheflag.domain.emptyPosition
import com.lamti.capturetheflag.domain.session.GeofenceEvents
import com.lamti.capturetheflag.platform.ArSupport
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lamti.capturetheflag.domain.LatLng
import com.lamti.capturetheflag.domain.GameEngine
import com.lamti.capturetheflag.domain.game.BattleMiniGame
import com.lamti.capturetheflag.domain.game.BattleState
import com.lamti.capturetheflag.domain.game.Game
import com.lamti.capturetheflag.domain.game.GamePlayer
import com.lamti.capturetheflag.domain.player.Player
import com.lamti.capturetheflag.domain.player.Team
import com.lamti.capturetheflag.presentation.ui.components.navigation.Screen
import com.lamti.capturetheflag.presentation.ui.fragments.ar.ArMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MapViewModel(
    private val gameEngine: GameEngine,
    private val geofenceEvents: GeofenceEvents,
    private val flagPlacer: FlagPlacer,
    private val arSupport: ArSupport,
    private val firestoreRepository: FirestoreRepository
) : ViewModel() {


    val livePosition: StateFlow<LatLng> = gameEngine.livePosition
    val initialPosition: StateFlow<LatLng> = gameEngine.initialPosition

    val game: StateFlow<Game> = gameEngine.game
    val player: StateFlow<Player> = gameEngine.player
    val otherPlayers: StateFlow<List<GamePlayer>> = gameEngine.otherPlayers

    val initialScreen: StateFlow<Screen> = gameEngine.initialScreen
    val stayInSplashScreen: StateFlow<Boolean> = gameEngine.stayInSplashScreen
    val enterBattleScreen: StateFlow<Boolean> = gameEngine.enterBattleScreen
    val enterGameOverScreen: StateFlow<Boolean> = gameEngine.enterGameOverScreen

    val showArFlagButton: StateFlow<Boolean> = gameEngine.showArFlagButton
    val showBattleButton: StateFlow<String> = gameEngine.showBattleButton
    val isPlayerReadyToBattle: StateFlow<Boolean> = gameEngine.isPlayerReadyToBattle
    val battleState: StateFlow<BattleState> = gameEngine.battleState
    val battleCountdownSeconds = gameEngine.battleCountdownSeconds
    val battlePlayerCount = gameEngine.battlePlayerCount
    val battleExpirySeconds = gameEngine.battleExpirySeconds
    val canJoinBattle = gameEngine.canJoinBattle

    fun setMultiplayerBattles(enabled: Boolean, onResult: (Boolean) -> Unit) = viewModelScope.launch {
        onResult(battleActionResult { gameEngine.setMultiplayerBattles(enabled) })
    }
    val battleWinner: StateFlow<String> = gameEngine.battleWinner
    val battleWinnerID: StateFlow<String> = gameEngine.battleWinnerID
    val battleRequestInProgress: StateFlow<Boolean> = gameEngine.battleRequestInProgress
    val battleRequestFailed: StateFlow<Boolean> = gameEngine.battleRequestFailed

    private var battleAcknowledgementJob: Job? = null
    private var battleFinishJob: Job? = null
    private var battleReadyJob: Job? = null

    fun clearBattleRequestFailure() = gameEngine.clearBattleRequestFailure()

    val isSafehouseDraggable: StateFlow<Boolean> = gameEngine.isSafehouseDraggable
    val canPlaceFlag: StateFlow<Boolean> = gameEngine.canPlaceFlag

    val qrCode: StateFlow<ImageBitmap?> = gameEngine.qrCode

    val arMode: StateFlow<ArMode> = gameEngine.arMode

    private var gameJobs: List<Job> = emptyList()

    /** Called when the player is logged in and the location is on. */
    fun start() {
        // The engine also stops when the app logs out by itself, because the account was deleted elsewhere.
        if (gameEngine.isObservingPlayer) return
        gameJobs.forEach { it.cancel() }
        gameEngine.wakeUpBattleServer()
        gameEngine.observePlayer()
        gameEngine.observeGame()
        gameJobs = listOf(
            viewModelScope.launch { gameEngine.getLastLocation() },
            viewModelScope.launch { geofenceEvents.enteredGeofenceID.collect(gameEngine::setEnteredGeofenceId) }
        )
        gameEngine.startLocationUpdates()
    }

    suspend fun getGame(id: String): Game? = gameEngine.getGame(id)

    fun logout(onLoggedOut: () -> Unit) = viewModelScope.launch {
        gameJobs.forEach { it.cancel() }
        gameJobs = emptyList()
        gameEngine.logout()
        onLoggedOut()
    }

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    fun hasPassword(): Boolean = firestoreRepository.hasPassword()

    fun deleteAccount(password: String, onResult: (AccountDeletion) -> Unit) {
        if (_isDeletingAccount.value) return
        _isDeletingAccount.value = true
        viewModelScope.launch {
            try {
                val result = gameEngine.deleteAccount(password)
                if (result == AccountDeletion.Deleted) {
                    gameJobs.forEach { it.cancel() }
                    gameJobs = emptyList()
                }
                onResult(result)
            } finally {
                _isDeletingAccount.value = false
            }
        }
    }

    /** Opens the camera, or does without it on a phone that can't show the flags. */
    fun onPlaceFlagClicked(onCamera: () -> Unit, onResult: (Boolean) -> Unit) = viewModelScope.launch {
        if (arSupport.isSupported()) onCamera() else {
            val position = livePosition.value.takeIf { it != emptyPosition() }
            onResult(position != null && flagPlacer.saveFlag(cloudAnchorID = "", position = position) && flagPlacer.confirmFlag())
        }
    }

    fun onFindFlagClicked(onCamera: () -> Unit, onResult: (Boolean) -> Unit) = viewModelScope.launch {
        if (arSupport.isSupported()) onCamera() else gameEngine.captureFlag(onResult)
    }

    fun onCreateGameClicked(title: String, miniGame: BattleMiniGame) =
        viewModelScope.launch { gameEngine.createNewGameWithRedCaptain(title, miniGame) }

    fun onGameCodeScanned(gameID: String) = viewModelScope.launch { gameEngine.addPlayerToGame(gameID) }

    fun onTeamButtonClicked(team: Team) = gameEngine.changePlayerTeam(team)

    fun onTeamOkButtonClicked() = viewModelScope.launch { gameEngine.addPlayerToTeam() }

    fun onStartGameClicked() = viewModelScope.launch { gameEngine.startGame() }

    fun onReadyButtonClicked(position: LatLng, gameRadius: Float, flagRadius: Float) = viewModelScope.launch {
        gameEngine.updateSafehouseAndForwardGameState(position, gameRadius, flagRadius)
    }

    fun onBattleButtonClicked() = viewModelScope.launch { gameEngine.createBattle() }

    fun onLostBattleButtonClicked(onResult: (Boolean) -> Unit = {}) {
        if (battleAcknowledgementJob?.isActive == true) return
        battleAcknowledgementJob = viewModelScope.launch {
            onResult(battleActionResult { gameEngine.looseBattle() })
        }
    }

    fun onGameOverOkClicked(onResult: (Boolean) -> Unit) = viewModelScope.launch {
        gameEngine.removePlayer(onResult)
    }

    fun readyToBattle(onResult: (Boolean) -> Unit = {}) {
        if (battleReadyJob?.isActive == true) return
        battleReadyJob = viewModelScope.launch {
            onResult(battleActionResult { gameEngine.readyToBattle() })
        }
    }

    fun onBattleWinnerFound(onResult: (Boolean) -> Unit = {}) {
        if (battleFinishJob?.isActive == true) return
        battleFinishJob = viewModelScope.launch {
            onResult(battleActionResult { gameEngine.onBattleWinnerFound() })
        }
    }

    private suspend fun battleActionResult(action: suspend () -> Boolean): Boolean = try {
        action()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        false
    }
}
