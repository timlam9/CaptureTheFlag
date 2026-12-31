package com.lamti.capturetheflag.data.firestore

import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlin.time.Clock
import kotlin.concurrent.Volatile
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.DocumentSnapshot
import dev.gitlive.firebase.database.FirebaseDatabase
import com.lamti.capturetheflag.domain.emptyPosition
import io.github.aakira.napier.Napier
import com.lamti.capturetheflag.domain.LatLng
import com.lamti.capturetheflag.data.firestore.GameRaw.Companion.toRaw
import com.lamti.capturetheflag.domain.game.ActivePlayer
import com.lamti.capturetheflag.domain.game.Battle
import com.lamti.capturetheflag.domain.game.BattleMiniGame
import com.lamti.capturetheflag.domain.game.GameBattles
import com.lamti.capturetheflag.domain.game.Game
import com.lamti.capturetheflag.domain.game.GameState
import com.lamti.capturetheflag.domain.game.GeofenceObject
import com.lamti.capturetheflag.domain.game.ProgressState
import com.lamti.capturetheflag.domain.player.Team
import com.lamti.capturetheflag.presentation.ui.DEFAULT_FLAG_RADIUS
import com.lamti.capturetheflag.presentation.ui.DEFAULT_GAME_RADIUS
import com.lamti.capturetheflag.utils.EMPTY
import com.lamti.capturetheflag.utils.FIRESTORE_LOGGER_TAG
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.conflate

class GamesRepository(
    private val firestore: FirebaseFirestore,
    private val ioDispatcher: CoroutineDispatcher,
    database: FirebaseDatabase,
    scope: CoroutineScope
) {
    @Volatile private var serverTimeOffset = 0L
    @Volatile private var isClockSynced = false

    init {
        // RTDB exposes Firebase's clock offset, shared by all battle deadlines.
        scope.launch {
            database.reference(".info/serverTimeOffset").valueEvents.listenOnMainThread()
                .catch { Napier.w("Firebase clock offset unavailable: ${it.message}") }
                .collect { serverTimeOffset = it.value<Double?>()?.toLong() ?: 0L }
        }
        scope.launch {
            database.reference(".info/connected").valueEvents.listenOnMainThread()
                .catch { Napier.w("Firebase connection state unavailable: ${it.message}") }
                .collect { if (it.value<Boolean?>() == true) isClockSynced = true }
        }
    }

    /** A phone with a wrong clock must not start or cancel battles before it knows the offset. */
    private suspend fun mutateBattleOnTime(gameID: String, transition: (Game) -> Game?): Boolean =
        isClockSynced && mutateBattle(gameID, transition)

    fun battleTimeMillis(): Long = Clock.System.now().toEpochMilliseconds() + serverTimeOffset

    fun observeGame(gameID: String): Flow<Game> = game(gameID).snapshots.listenOnMainThread().mapNotNull { it.toGame() }.conflate()

    suspend fun getGame(id: String): Game? = withContext(ioDispatcher) {
        // A code from the camera or the keyboard isn't always a valid name for a document.
        if (id.isBlank() || '/' in id) return@withContext null
        try {
            game(id).get().toGame()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.e("[$FIRESTORE_LOGGER_TAG] ${e.message}")
            null
        }
    }

    suspend fun createGame(id: String, title: String, miniGame: BattleMiniGame, position: LatLng, userID: String): Boolean =
        write("Create game") {
            val game = initialGame(id = id, title = title, miniGame = miniGame, position = position, userID = userID)
            game(id).set(GameRaw.serializer(), game.toRaw(), merge = true)
        }

    suspend fun updateGame(gameID: String, transform: (Game) -> Game): Boolean = write("Update game") {
        val gameRef = game(gameID)
        firestore.runTransaction {
            val latestGame = requireNotNull(get(gameRef).toGame()) { "Game $gameID does not exist" }
            val updatedGame = transform(latestGame)
            require(updatedGame.gameID == gameID && updatedGame.gameID == latestGame.gameID) {
                "Game transforms must preserve the game ID"
            }
            require(updatedGame.battles == latestGame.battles) {
                "Battle updates must use dedicated battle methods"
            }
            set(gameRef, GameRaw.serializer(), updatedGame.toRaw())
        }
    }

    private fun game(id: String) = firestore.collection(COLLECTION_GAMES).document(id)

    private fun DocumentSnapshot.toGame(): Game? = if (exists) data(GameRaw.serializer()).toGame() else null

    private suspend fun write(name: String, action: suspend () -> Unit): Boolean = withContext(ioDispatcher) {
        try {
            action()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.e("[$FIRESTORE_LOGGER_TAG] $name error: ${e.message}")
            false
        }
    }

    private fun initialGame(
        id: String,
        title: String,
        miniGame: BattleMiniGame = BattleMiniGame.None,
        flagRadius: Float = DEFAULT_FLAG_RADIUS,
        gameRadius: Float = DEFAULT_GAME_RADIUS,
        position: LatLng,
        userID: String
    ) = Game(
        gameID = id,
        title = title,
        flagRadius = flagRadius,
        gameRadius = gameRadius,
        gameState = GameState(
            safehouse = GeofenceObject(
                position = position,
                isPlaced = true,
                isDiscovered = true,
                id = EMPTY,
                timestamp = Clock.System.now()
            ),
            greenFlag = GeofenceObject(
                position = emptyPosition(),
                isPlaced = false,
                isDiscovered = false,
                id = EMPTY,
                timestamp = Clock.System.now()
            ),
            redFlag = GeofenceObject(
                position = emptyPosition(),
                isPlaced = false,
                isDiscovered = false,
                id = EMPTY,
                timestamp = Clock.System.now()
            ),
            greenFlagCaptured = null,
            redFlagCaptured = null,
            state = ProgressState.Created,
            winners = Team.Unknown
        ),
        battleMiniGame = miniGame,
        redPlayers = listOf(ActivePlayer(id = userID, hasLost = false)),
        greenPlayers = emptyList(),
        battles = emptyList()
    )

    suspend fun deleteGame(gameID: String): Boolean = write("Delete game") { game(gameID).delete() }

    suspend fun updateBattles(gameID: String, battle: Battle): Boolean =
        mutateBattleOnTime(gameID) { GameBattles.add(it, battle, battleTimeMillis()) }

    suspend fun joinBattle(gameID: String, battleID: String, playerID: String): Boolean =
        mutateBattleOnTime(gameID) { GameBattles.join(it, battleID, playerID, battleTimeMillis()) }

    suspend fun startBattle(gameID: String, battleID: String, playerID: String): Boolean =
        mutateBattleOnTime(gameID) { GameBattles.start(it, battleID, playerID, battleTimeMillis()) }

    suspend fun updateReadyToBattle(gameID: String, battleID: String, playerID: String): Boolean =
        mutateBattleOnTime(gameID) { GameBattles.ready(it, battleID, playerID, battleTimeMillis()) }

    suspend fun finishBattle(gameID: String, battleID: String, playerID: String, winnerName: String): Boolean =
        mutateBattle(gameID) { GameBattles.finish(it, battleID, playerID, winnerName) }

    suspend fun acknowledgeBattle(gameID: String, battleID: String, playerID: String, playerName: String): Boolean =
        mutateBattle(gameID) { GameBattles.acknowledge(it, battleID, playerID, playerName) }

    suspend fun expireBattle(gameID: String, battleID: String): Boolean =
        mutateBattleOnTime(gameID) { GameBattles.expire(it, battleID, battleTimeMillis()) }

    suspend fun leaveGame(gameID: String, playerID: String): Boolean =
        mutateBattle(gameID) { GameBattles.leave(it, playerID) }

    private suspend fun mutateBattle(gameID: String, transition: (Game) -> Game?): Boolean =
        withContext(ioDispatcher) {
            try {
                val gameRef = game(gameID)
                firestore.runTransaction {
                    val latest = get(gameRef).toGame() ?: return@runTransaction false
                    val updated = transition(latest) ?: return@runTransaction false
                    // Firestore retries this pure transition against the latest committed state.
                    if (updated != latest) set(gameRef, GameRaw.serializer(), updated.toRaw(), merge = true)
                    true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Napier.e("[$FIRESTORE_LOGGER_TAG] Battle transaction failed", e)
                false
            }
        }

    private companion object {

        const val COLLECTION_GAMES = "games"
    }
}
