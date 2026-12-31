package com.lamti.capturetheflag.domain

import com.lamti.capturetheflag.domain.game.GameState
import com.lamti.capturetheflag.domain.game.GeofenceObject
import com.lamti.capturetheflag.domain.game.ProgressState
import com.lamti.capturetheflag.domain.player.Team
import kotlin.time.Clock

/** Writes the flag of the player's team in the game. The game starts when both teams have placed theirs. */
class FlagPlacer(
    private val gameEngine: GameEngine,
    private val firestoreRepository: FirestoreRepository
) {

    /** @param cloudAnchorID where the flag is for the cameras. Empty if it was placed without one. */
    suspend fun saveFlag(cloudAnchorID: String, position: LatLng): Boolean = updateFlag {
        it.copy(
            id = cloudAnchorID,
            position = position,
            isPlaced = false,
            isDiscovered = false,
            timestamp = Clock.System.now()
        )
    }

    suspend fun confirmFlag(): Boolean = updateFlag { it.copy(isPlaced = true) }

    private suspend fun updateFlag(change: (GeofenceObject) -> GeofenceObject): Boolean {
        val team = gameEngine.player.value.gameDetails?.team
        if (team != Team.Red && team != Team.Green) return false
        return firestoreRepository.updateGame(gameEngine.game.value.gameID) { game ->
            val state = if (team == Team.Red) game.gameState.copy(redFlag = change(game.gameState.redFlag))
            else game.gameState.copy(greenFlag = change(game.gameState.greenFlag))
            game.copy(gameState = state.startedIfReady())
        }
    }

    private fun GameState.startedIfReady() =
        if (state == ProgressState.SettingFlags && redFlag.isPlaced && greenFlag.isPlaced) copy(state = ProgressState.Started)
        else this
}
