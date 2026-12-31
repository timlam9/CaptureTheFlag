package com.lamti.capturetheflag.domain.game

import kotlin.time.Clock
/** Applies the shared battle rules to the app's [Game]. Null rejects the operation. */
object GameBattles {

    fun add(game: Game, battle: Battle, now: Long = Clock.System.now().toEpochMilliseconds()): Game? =
        game.change { BattleSynchronization.add(it, battle, now) }

    fun join(game: Game, battleID: String, playerID: String, now: Long): Game? =
        game.change { BattleSynchronization.join(it, battleID, playerID, now) }

    fun start(game: Game, battleID: String, playerID: String, now: Long): Game? =
        game.change { BattleSynchronization.start(it, battleID, playerID, now) }

    fun ready(game: Game, battleID: String, playerID: String, now: Long = Clock.System.now().toEpochMilliseconds()): Game? =
        game.change { BattleSynchronization.ready(it, battleID, playerID, now) }

    fun finish(game: Game, battleID: String, playerID: String, winnerName: String): Game? =
        game.change { BattleSynchronization.finish(it, battleID, playerID, winnerName) }

    fun acknowledge(game: Game, battleID: String, playerID: String, playerName: String): Game? =
        game.change { BattleSynchronization.acknowledge(it, battleID, playerID, playerName) }

    fun expire(game: Game, battleID: String, now: Long): Game? =
        game.change { BattleSynchronization.expire(it, battleID, now) }

    fun leave(game: Game, playerID: String): Game =
        game.change { BattleSynchronization.leave(it, playerID) } ?: game

    private fun Game.change(transition: (BattleGame) -> BattleGame?): Game? {
        val current = BattleGame(
            isStarted = gameState.state == ProgressState.Started,
            battleMiniGame = battleMiniGame,
            multiplayerBattles = multiplayerBattles,
            redPlayers = redPlayers,
            greenPlayers = greenPlayers,
            battles = battles,
            redFlagCaptured = gameState.redFlagCaptured,
            greenFlagCaptured = gameState.greenFlagCaptured
        )
        val updated = transition(current) ?: return null
        if (updated === current) return this
        return copy(
            redPlayers = updated.redPlayers,
            greenPlayers = updated.greenPlayers,
            battles = updated.battles,
            gameState = gameState.copy(
                redFlagCaptured = updated.redFlagCaptured,
                greenFlagCaptured = updated.greenFlagCaptured
            )
        )
    }
}
