package com.lamti.capturetheflag.domain.session

import com.lamti.capturetheflag.data.location.LocationRepository
import com.lamti.capturetheflag.domain.FirestoreRepository
import com.lamti.capturetheflag.domain.LatLng
import com.lamti.capturetheflag.domain.emptyPosition
import com.lamti.capturetheflag.domain.game.Game
import com.lamti.capturetheflag.domain.game.GamePlayer
import com.lamti.capturetheflag.domain.game.ProgressState
import com.lamti.capturetheflag.domain.isInRangeOf
import com.lamti.capturetheflag.domain.player.Player
import com.lamti.capturetheflag.domain.player.Team
import com.lamti.capturetheflag.platform.Notifier
import com.lamti.capturetheflag.platform.Sound
import com.lamti.capturetheflag.platform.SoundPlayer
import com.lamti.capturetheflag.platform.Toaster
import com.lamti.capturetheflag.presentation.ui.DEFAULT_BATTLE_RANGE
import com.lamti.capturetheflag.utils.EMPTY
import com.lamti.capturetheflag.utils.SERVICE_LOCATION_LOGGER_TAG
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** What runs from the start to the end of a game, also in the background: it shares the player's position and looks for opponents. */
class GameSession(
    private val locationRepository: LocationRepository,
    private val firestoreRepository: FirestoreRepository,
    private val notifier: Notifier,
    private val soundPlayer: SoundPlayer,
    private val toaster: Toaster,
    private val scope: CoroutineScope,
    private val isAppInForeground: () -> Boolean
) {

    private var job: Job? = null
    private val livePosition = MutableStateFlow(emptyPosition())
    private val game = MutableStateFlow(Game.initialGame())
    private val player = MutableStateFlow(Player.emptyPlayer())
    private val opponentName = MutableStateFlow(EMPTY)

    val isRunning get() = job?.isActive == true

    fun start() {
        if (isRunning) return
        soundPlayer.play(Sound.StartGame)
        toaster.show("Game started")
        job = scope.launch {
            launch { observePlayer() }
            launch { shareLocation() }
            launch { notifyAboutOpponents() }
        }
    }

    fun stop(isGameOver: Boolean) {
        if (!isRunning) return
        job?.cancel()
        job = null
        if (!isGameOver) return
        if (isAppInForeground()) soundPlayer.play(Sound.GameOver)
        else notifier.notify(title = "Game over!", content = "The game is over", sound = Sound.GameOver)
    }

    /** Follows the player, their current game and the positions in it, with one listener for each. */
    private suspend fun observePlayer() = firestoreRepository.observePlayer()
        .onEach { player.value = it }
        .map { it.gameDetails?.gameID.orEmpty() }
        .distinctUntilChanged()
        .catch { logError(it) }
        .collectLatest { gameID ->
            game.value = Game.initialGame()
            opponentName.value = EMPTY
            if (gameID.isEmpty()) return@collectLatest
            coroutineScope {
                launch { firestoreRepository.observeGame(gameID).catch { logError(it) }.collect { game.value = it } }
                launch {
                    firestoreRepository.observePlayersPosition(gameID).catch { logError(it) }.collect(::lookForOpponent)
                }
            }
        }

    private suspend fun shareLocation() = locationRepository.locationFlow()
        .catch { logError(it) }
        .collect {
            livePosition.value = it
            firestoreRepository.uploadGamePlayer(player.value, it)
        }

    private suspend fun notifyAboutOpponents(): Unit = opponentName.collect {
        if (it != EMPTY) notifier.notify(
            title = "Opponent Found: $it",
            content = "Tap to battle them",
            sound = Sound.BattleFound
        )
    }

    private fun lookForOpponent(players: List<GamePlayer>) {
        val currentGame = game.value
        val playerID = player.value.userID
        val playerTeam = player.value.gameDetails?.team ?: Team.Unknown
        val battlingPlayers = currentGame.battles.flatMap { it.players }.map { it.id }
        val lostPlayers = (currentGame.redPlayers + currentGame.greenPlayers).filter { it.hasLost }.map { it.id }
        val unavailablePlayers = (battlingPlayers + lostPlayers).toSet()
        val canBattle = !isAppInForeground() &&
            currentGame.gameState.state == ProgressState.Started &&
            playerID !in unavailablePlayers &&
            livePosition.value.isInBattleableZoneOf(currentGame)

        val opponent = if (canBattle) players.firstOrNull { candidate ->
            candidate.id != playerID &&
                candidate.id !in unavailablePlayers &&
                candidate.team != playerTeam &&
                candidate.position.isInBattleableZoneOf(currentGame) &&
                livePosition.value.isInRangeOf(candidate.position, DEFAULT_BATTLE_RANGE)
        } else null
        opponentName.value = opponent?.username ?: EMPTY
    }

    private fun logError(error: Throwable) = Napier.e("[$SERVICE_LOCATION_LOGGER_TAG] ${error.message}")
}

/** Inside the game, but out of the safehouse and the flags. */
fun LatLng.isInBattleableZoneOf(game: Game): Boolean = with(game) {
    isInRangeOf(gameState.safehouse.position, gameRadius) &&
        !isInRangeOf(gameState.safehouse.position, flagRadius) &&
        !isInRangeOf(gameState.redFlag.position, flagRadius) &&
        !isInRangeOf(gameState.greenFlag.position, flagRadius)
}
