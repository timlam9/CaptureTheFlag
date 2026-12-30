package com.lamti.capturetheflag.data.location.service

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.maps.model.LatLng
import com.lamti.capturetheflag.R
import com.lamti.capturetheflag.data.location.LocationRepository
import com.lamti.capturetheflag.domain.FirestoreRepository
import com.lamti.capturetheflag.domain.game.Game
import com.lamti.capturetheflag.domain.game.Game.Companion.initialGame
import com.lamti.capturetheflag.domain.game.GamePlayer
import com.lamti.capturetheflag.domain.game.ProgressState
import com.lamti.capturetheflag.domain.player.Player
import com.lamti.capturetheflag.domain.player.Team
import com.lamti.capturetheflag.presentation.ui.DEFAULT_BATTLE_RANGE
import com.lamti.capturetheflag.presentation.ui.playSound
import com.lamti.capturetheflag.presentation.ui.toLatLng
import com.lamti.capturetheflag.utils.EMPTY
import com.lamti.capturetheflag.utils.SERVICE_LOCATION_LOGGER_TAG
import com.lamti.capturetheflag.utils.emptyPosition
import com.lamti.capturetheflag.utils.isInRangeOf
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@AndroidEntryPoint
class LocationServiceImpl @Inject constructor() : LifecycleService() {

    @Inject lateinit var locationRepository: LocationRepository
    @Inject lateinit var notificationHelper: NotificationHelper
    @Inject lateinit var firestoreRepository: FirestoreRepository

    private var isServiceRunning = false
    private var locationUpdates: Job? = null
    private var observePlayerJob: Job? = null
    private var notificationsJob: Job? = null

    private val _livePosition: MutableStateFlow<LatLng> = MutableStateFlow(emptyPosition())
    private val _game: MutableStateFlow<Game> = MutableStateFlow(initialGame())
    private val _player: MutableStateFlow<Player> = MutableStateFlow(Player.emptyPlayer())
    private val _showBattleNotification: MutableStateFlow<String> = MutableStateFlow(EMPTY)

    private val battleSound: Uri = Uri.parse("android.resource://com.lamti.capturetheflag/" + R.raw.battle_found)
    private val startGameSound: Uri = Uri.parse("android.resource://com.lamti.capturetheflag/" + R.raw.start_game)
    private val gameOverSound: Uri = Uri.parse("android.resource://com.lamti.capturetheflag/" + R.raw.game_over)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        intent?.extras?.run {
            Timber.d("[$SERVICE_LOCATION_LOGGER_TAG] ${getSerializable(SERVICE_COMMAND)} command is received")

            when (getSerializable(SERVICE_COMMAND) as LocationServiceCommand) {
                LocationServiceCommand.Start -> {
                    playSound(startGameSound)
                    Toast.makeText(this@LocationServiceImpl, "Game started", Toast.LENGTH_LONG).show()

                    startFlagForegroundService()
                    startLocationUpdates()
                    observePlayer()
                    showNotificationListener()
                }
                LocationServiceCommand.Stop -> {
                    if (isAppInForeground())
                        playSound(gameOverSound)
                    else
                        notificationHelper.showEventNotification(
                            title = "Game over!",
                            content = "The game is over",
                            sound = gameOverSound
                        )

                    isServiceRunning = false
                    locationUpdates?.cancel()
                    observePlayerJob?.cancel()
                    notificationsJob?.cancel()
                    stopSelf()

                    return START_NOT_STICKY
                }
            }
        }

        return START_STICKY
    }

    /** Follows the player, their current game and the positions in it, with one listener for each. */
    private fun observePlayer() {
        observePlayerJob?.cancel()
        observePlayerJob = lifecycleScope.launch {
            firestoreRepository.observePlayer()
                .onEach { _player.value = it }
                .map { it.gameDetails?.gameID.orEmpty() }
                .distinctUntilChanged()
                .collectLatest { gameID ->
                    _game.value = initialGame()
                    _showBattleNotification.value = EMPTY
                    if (gameID.isEmpty()) return@collectLatest
                    coroutineScope {
                        launch { firestoreRepository.observeGame(gameID).collect { _game.value = it } }
                        launch { firestoreRepository.observePlayersPosition(gameID).collect(::foundOpponentToBattle) }
                    }
                }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Timber.d("[$SERVICE_LOCATION_LOGGER_TAG] Location Service is created")
    }

    override fun onDestroy() {
        super.onDestroy()
        Timber.d("[$SERVICE_LOCATION_LOGGER_TAG] Location Service is destroyed")

        isServiceRunning = false
        locationUpdates?.cancel()
    }

    private fun startFlagForegroundService() {
        if (!isServiceRunning) startForeground(NotificationHelper.NOTIFICATION_ID, notificationHelper.getNotification())
        isServiceRunning = true
    }

    private fun startLocationUpdates() {
        locationUpdates?.cancel()
        locationUpdates = locationRepository.locationFlow()
            .onEach { location ->
                _livePosition.update { location.toLatLng() }
                firestoreRepository.uploadGamePlayer(_player.value, location.toLatLng())
            }
            .flowOn(Dispatchers.IO)
            .launchIn(lifecycleScope)
    }

    private fun foundOpponentToBattle(players: List<GamePlayer>) {
        val game = _game.value
        val playerID = _player.value.userID
        val playerTeam = _player.value.gameDetails?.team ?: Team.Unknown
        val battlingPlayers = game.battles.flatMap { it.players }.map { it.id }
        val lostPlayers = (game.redPlayers + game.greenPlayers).filter { it.hasLost }.map { it.id }
        val unavailablePlayers = (battlingPlayers + lostPlayers).toSet()
        val canBattle = !isAppInForeground() &&
            game.gameState.state == ProgressState.Started &&
            playerID !in unavailablePlayers &&
            _livePosition.value.isInBattleableGameZone()

        val opponent = if (canBattle) players.firstOrNull { player ->
            player.id != playerID &&
                player.id !in unavailablePlayers &&
                player.team != playerTeam &&
                player.position.isInBattleableGameZone() &&
                _livePosition.value.isInRangeOf(player.position, DEFAULT_BATTLE_RANGE)
        } else null
        _showBattleNotification.value = opponent?.username ?: EMPTY
    }

    private fun showNotificationListener() {
        notificationsJob?.cancel()
        notificationsJob = battleNotifications()
    }

    private fun battleNotifications(): Job = _showBattleNotification.onEach {
        if (it != EMPTY) notificationHelper.showEventNotification(
            title = "Opponent Found: $it",
            content = "Tap to battle him",
            sound = battleSound
        )
    }.flowOn(Dispatchers.IO)
        .launchIn(lifecycleScope)

    // Position extensions
    private fun LatLng.isInBattleableGameZone() =
        isInsideGame() && !isInsideSafehouse() && !isInsideRedFlag() && !isInsideGreenFlag()

    private fun LatLng.isInsideGame() = isInRangeOf(_game.value.gameState.safehouse.position, _game.value.gameRadius)

    private fun LatLng.isInsideSafehouse() = isInRangeOf(_game.value.gameState.safehouse.position, _game.value.flagRadius)

    private fun LatLng.isInsideGreenFlag() = isInRangeOf(_game.value.gameState.greenFlag.position, _game.value.flagRadius)

    private fun LatLng.isInsideRedFlag() = isInRangeOf(_game.value.gameState.redFlag.position, _game.value.flagRadius)

    companion object {

        const val SERVICE_COMMAND = "service_command"
    }

}
