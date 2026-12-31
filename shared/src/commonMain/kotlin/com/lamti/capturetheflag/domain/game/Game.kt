package com.lamti.capturetheflag.domain.game

import com.lamti.capturetheflag.domain.emptyPosition
import kotlin.time.Instant
import kotlin.time.Clock
import com.lamti.capturetheflag.domain.LatLng
import com.lamti.capturetheflag.domain.player.Team
import com.lamti.capturetheflag.presentation.ui.DEFAULT_FLAG_RADIUS
import com.lamti.capturetheflag.presentation.ui.DEFAULT_GAME_RADIUS
import com.lamti.capturetheflag.utils.EMPTY

data class Game(
    val gameID: String,
    val title: String,
    val flagRadius: Float,
    val gameRadius: Float,
    val gameState: GameState,
    val battleMiniGame: BattleMiniGame,
    val redPlayers: List<ActivePlayer>,
    val greenPlayers: List<ActivePlayer>,
    val battles: List<Battle>,
    val multiplayerBattles: Boolean = false,
) {

    companion object {

        fun initialGame(
            position: LatLng = emptyPosition(),
            gameID: String = EMPTY,
            title: String = EMPTY,
            battleMiniGame: BattleMiniGame = BattleMiniGame.None,
            flagRadius: Float = DEFAULT_FLAG_RADIUS,
            gameRadius: Float = DEFAULT_GAME_RADIUS,
        ) = Game(
            gameID = gameID,
            title = title,
            flagRadius = flagRadius,
            gameRadius = gameRadius,
            gameState = GameState.initialGameState(position = position),
            battleMiniGame = battleMiniGame,
            redPlayers = emptyList(),
            greenPlayers = emptyList(),
            battles = emptyList()
        )
    }
}

data class GameState(
    val safehouse: GeofenceObject,
    val greenFlag: GeofenceObject,
    val redFlag: GeofenceObject,
    val greenFlagCaptured: String?,
    val redFlagCaptured: String?,
    val state: ProgressState,
    val winners: Team
) {

    companion object {

        fun initialGameState(position: LatLng = emptyPosition()) = GameState(
            safehouse = GeofenceObject(
                position = position,
                isPlaced = false,
                isDiscovered = false,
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
            state = ProgressState.Idle,
            winners = Team.Unknown
        )
    }
}

data class GeofenceObject(
    val position: LatLng,
    val isPlaced: Boolean,
    val isDiscovered: Boolean,
    val id: String,
    val timestamp: Instant = Clock.System.now()
)

enum class ProgressState {

    Idle,
    Created,
    SettingGame,
    SettingFlags,
    Started,
    Ended
}

data class GamePlayer(
    val id: String,
    val team: Team,
    val position: LatLng,
    val username: String,
)
