package com.lamti.capturetheflag.data.firestore

import io.github.aakira.napier.Napier
import com.lamti.capturetheflag.domain.LatLng
import com.lamti.capturetheflag.data.authentication.AuthenticationRepository
import com.lamti.capturetheflag.data.authentication.SocialProvider
import com.lamti.capturetheflag.data.battle.BattleServer
import com.lamti.capturetheflag.domain.FirestoreRepository
import com.lamti.capturetheflag.domain.game.Battle
import com.lamti.capturetheflag.domain.game.BattleMiniGame
import com.lamti.capturetheflag.domain.game.Game
import com.lamti.capturetheflag.domain.game.GamePlayer
import com.lamti.capturetheflag.domain.player.Player
import com.lamti.capturetheflag.domain.player.PlayerDetails
import com.lamti.capturetheflag.domain.player.SocialLoginResult
import com.lamti.capturetheflag.domain.player.playerName
import com.lamti.capturetheflag.utils.EMPTY
import com.lamti.capturetheflag.utils.LOGGER_TAG
import kotlinx.coroutines.flow.Flow

class FirestoreRepositoryImpl(
    private val authenticationRepository: AuthenticationRepository,
    private val databaseRepository: FirebaseDatabaseRepository,
    private val playersRepository: PlayersRepository,
    private val gamesRepository: GamesRepository,
    private val battleServer: BattleServer
) : FirestoreRepository {

    // Authentication
    private val userID
        get() = authenticationRepository.getCurrentUser()?.uid ?: EMPTY

    override suspend fun registerUser(
        email: String,
        password: String,
        username: String
    ): Boolean = authenticationRepository.registerUser(email = email, password = password)?.let { uid ->
        playersRepository.updatePlayer(
            player = Player(
                userID = uid,
                status = Player.Status.Online,
                details = PlayerDetails(username = username, email = email),
                gameDetails = null
            )
        )
        true
    } ?: false

    override suspend fun loginUser(email: String, password: String): Boolean =
        authenticationRepository.loginUser(email, password) && ensurePlayer(name = null)

    override suspend fun loginWith(provider: SocialProvider): SocialLoginResult {
        val (result, name) = authenticationRepository.loginWith(provider)
        return if (result == SocialLoginResult.LoggedIn && !ensurePlayer(name)) SocialLoginResult.Failed else result
    }

    /** The game doesn't open without a profile, and only the registration with an email makes one. */
    private suspend fun ensurePlayer(name: String?): Boolean {
        val user = authenticationRepository.getCurrentUser() ?: return false
        val isReady = when (playersRepository.hasPlayer(user.uid)) {
            true -> true
            false -> playersRepository.updatePlayer(
                Player(
                    userID = user.uid,
                    status = Player.Status.Online,
                    details = PlayerDetails(username = playerName(name ?: user.displayName), email = user.email.orEmpty()),
                    gameDetails = null
                )
            )
            null -> false
        }
        if (!isReady) logout()
        return isReady
    }

    override suspend fun logout() = authenticationRepository.logout()

    override fun hasPassword(): Boolean = authenticationRepository.socialProvider == null

    override suspend fun confirmLogin(password: String) = authenticationRepository.confirmLogin(password)

    override suspend fun deleteAccount(): Boolean {
        // The profile goes first: without the login nobody may delete it.
        val player = getPlayer()
        if (!playersRepository.deletePlayer(userID)) return false
        if (authenticationRepository.deleteUser()) return true
        player?.let { playersRepository.updatePlayer(it) }
        return false
    }

    // Players
    override fun observePlayer(): Flow<Player> {
        Napier.d("[$LOGGER_TAG] Observe player: $userID")
        return playersRepository.observePlayer(userID)
    }

    override suspend fun getPlayer(): Player? = playersRepository.getPlayer(userID)

    override suspend fun hasPlayer(): Boolean? = playersRepository.hasPlayer(userID)

    override suspend fun updatePlayer(player: Player) = playersRepository.updatePlayer(player)

    // Games
    override fun battleTimeMillis(): Long = gamesRepository.battleTimeMillis()

    override suspend fun wakeUpBattleServer(): Boolean = battleServer.wakeUp()

    override fun observeGame(gameID: String): Flow<Game> = gamesRepository.observeGame(gameID)

    override suspend fun getGame(id: String): Game? = gamesRepository.getGame(id)

    override suspend fun updateGame(gameID: String, transform: (Game) -> Game): Boolean =
        gamesRepository.updateGame(gameID, transform)

    override suspend fun updateBattles(gameID: String, battle: Battle): Boolean =
        battle.players.firstOrNull { it.id != userID }
            ?.let { battleServer.act(gameID, "battles", mapOf("opponentID" to it.id)) }
            ?: gamesRepository.updateBattles(gameID, battle)

    override suspend fun joinBattle(gameID: String, battleID: String, playerID: String): Boolean =
        battleServer.act(gameID, "battles/$battleID/join")
            ?: gamesRepository.joinBattle(gameID, battleID, playerID)

    override suspend fun startBattle(gameID: String, battleID: String, playerID: String): Boolean =
        battleServer.act(gameID, "battles/$battleID/tick")
            ?: gamesRepository.startBattle(gameID, battleID, playerID)

    override suspend fun expireBattle(gameID: String, battleID: String): Boolean =
        battleServer.act(gameID, "battles/$battleID/tick")
            ?: gamesRepository.expireBattle(gameID, battleID)

    override suspend fun updateReadyToBattle(gameID: String, battleID: String, playerID: String): Boolean =
        battleServer.act(gameID, "battles/$battleID/ready")
            ?: gamesRepository.updateReadyToBattle(gameID, battleID, playerID)

    override suspend fun finishBattle(gameID: String, battleID: String, playerID: String, winnerName: String): Boolean =
        battleServer.act(gameID, "battles/$battleID/win")
            ?: gamesRepository.finishBattle(gameID, battleID, playerID, winnerName)

    override suspend fun acknowledgeBattle(gameID: String, battleID: String, playerID: String, playerName: String): Boolean =
        battleServer.act(gameID, "battles/$battleID/acknowledge")
            ?: gamesRepository.acknowledgeBattle(gameID, battleID, playerID, playerName)

    override suspend fun createGame(
        id: String,
        title: String,
        miniGame: BattleMiniGame,
        position: LatLng,
        player: Player
    ): Boolean = gamesRepository.createGame(
        id = id,
        title = title,
        miniGame = miniGame,
        position = position,
        userID = player.userID
    )

    // Firebase Database
    override fun observePlayersPosition(gameID: String) = databaseRepository.observePlayersPosition(gameID)

    override fun uploadGamePlayer(player: Player, position: LatLng) {
        val currentPlayer = player.takeIf { it.userID.isNotBlank() && it.userID == userID } ?: return
        if (currentPlayer.status != Player.Status.Playing) return
        val gameDetails = currentPlayer.gameDetails ?: return

        databaseRepository.updateGamePlayer(
            gameID = gameDetails.gameID,
            player = GamePlayer(
                id = userID,
                team = gameDetails.team,
                position = position,
                username = currentPlayer.details.username
            )
        )
    }

    override suspend fun deleteGamePlayer(gameID: String, playerID: String): Boolean =
        databaseRepository.deleteGamePlayer(gameID, playerID)

    override suspend fun deleteGame(gameID: String): Boolean = gamesRepository.deleteGame(gameID)

    override suspend fun leaveGame(gameID: String, playerID: String): Boolean =
        battleServer.act(gameID, "leave")
            ?: gamesRepository.leaveGame(gameID, playerID)

    override suspend fun deleteFirebaseGame(gameID: String): Boolean = databaseRepository.deleteGame(gameID)
}
