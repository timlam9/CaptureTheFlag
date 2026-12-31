package com.lamti.capturetheflag.domain

import com.lamti.capturetheflag.data.authentication.SocialProvider
import com.lamti.capturetheflag.domain.game.Battle
import com.lamti.capturetheflag.domain.game.BattleMiniGame
import com.lamti.capturetheflag.domain.game.Game
import com.lamti.capturetheflag.domain.game.GamePlayer
import com.lamti.capturetheflag.domain.player.AccountDeletion
import com.lamti.capturetheflag.domain.player.Player
import com.lamti.capturetheflag.domain.player.SocialLoginResult
import kotlinx.coroutines.flow.Flow

interface FirestoreRepository {

    // Authentication
    suspend fun registerUser(email: String, password: String, username: String): Boolean

    suspend fun loginUser(email: String, password: String): Boolean

    suspend fun logout()

    suspend fun loginWith(provider: SocialProvider): SocialLoginResult

    /** False for an account of Google or Apple. */
    fun hasPassword(): Boolean

    /** Returns null when it is the player's login. An account without a password asks its own service. */
    suspend fun confirmLogin(password: String): AccountDeletion?

    /** Deletes the player's profile and login. The login must have just been confirmed. */
    suspend fun deleteAccount(): Boolean

    // Players
    fun observePlayer(): Flow<Player>

    suspend fun getPlayer(): Player?

    /** Null when there is no answer. */
    suspend fun hasPlayer(): Boolean?

    suspend fun updatePlayer(player: Player) :Boolean

    // Games
    fun battleTimeMillis(): Long

    suspend fun wakeUpBattleServer(): Boolean

    fun observeGame(gameID: String): Flow<Game>

    suspend fun getGame(id: String): Game?

    suspend fun updateGame(gameID: String, transform: (Game) -> Game): Boolean

    suspend fun createGame(id: String, title: String, miniGame: BattleMiniGame, position: LatLng, player: Player): Boolean

    suspend fun deleteGame(gameID: String): Boolean

    suspend fun leaveGame(gameID: String, playerID: String): Boolean

    // Database repository
    fun observePlayersPosition(gameID: String): Flow<List<GamePlayer>>

    fun uploadGamePlayer(player: Player, position: LatLng)

    suspend fun deleteGamePlayer(gameID: String, playerID: String): Boolean

    suspend fun deleteFirebaseGame(gameID: String): Boolean

    suspend fun updateBattles(gameID: String, battle: Battle): Boolean

    suspend fun joinBattle(gameID: String, battleID: String, playerID: String): Boolean

    suspend fun startBattle(gameID: String, battleID: String, playerID: String): Boolean

    suspend fun expireBattle(gameID: String, battleID: String): Boolean

    suspend fun updateReadyToBattle(gameID: String, battleID: String, playerID: String): Boolean

    suspend fun finishBattle(gameID: String, battleID: String, playerID: String, winnerName: String): Boolean

    suspend fun acknowledgeBattle(gameID: String, battleID: String, playerID: String, playerName: String): Boolean
}
