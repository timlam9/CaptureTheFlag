package com.lamti.capturetheflag.server

import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.Firestore
import com.lamti.capturetheflag.domain.game.ActivePlayer
import com.lamti.capturetheflag.domain.game.Battle
import com.lamti.capturetheflag.domain.game.BattleGame
import com.lamti.capturetheflag.domain.game.BattleMiniGame
import com.lamti.capturetheflag.domain.game.BattleState
import com.lamti.capturetheflag.domain.game.BattlingPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible

interface GameStore {

    /** Applies the change on the latest state of the game. Null when the game or the change is rejected. */
    suspend fun change(gameID: String, transition: (BattleGame) -> BattleGame?): BattleGame?

    suspend fun username(playerID: String): String
}

/** Reads and writes the documents of the app, and only the fields that the battles change. */
class FirestoreGameStore(private val firestore: Firestore) : GameStore {

    override suspend fun change(gameID: String, transition: (BattleGame) -> BattleGame?): BattleGame? =
        runInterruptible(Dispatchers.IO) {
            val document = firestore.collection("games").document(gameID)
            firestore.runTransaction { transaction ->
                val current = transaction.get(document).get().takeIf { it.exists() }?.toBattleGame()
                val updated = current?.let(transition)
                if (updated != null && updated != current) transaction.update(document, updated.toFields())
                updated
            }.get()
        }

    override suspend fun username(playerID: String): String = runInterruptible(Dispatchers.IO) {
        firestore.collection("players").document(playerID).get().get().getString("details.username").orEmpty()
    }

    private fun DocumentSnapshot.toBattleGame() = BattleGame(
        isStarted = getString("gameState.state") == "Started",
        battleMiniGame = enumOf(getString("battleMiniGame"), BattleMiniGame.None),
        multiplayerBattles = getBoolean("multiplayerBattles") ?: false,
        redPlayers = maps(get("redPlayers")).map { it.toActivePlayer() },
        greenPlayers = maps(get("greenPlayers")).map { it.toActivePlayer() },
        battles = maps(get("battles")).map { it.toBattle() },
        redFlagCaptured = getString("gameState.redFlagCaptured"),
        greenFlagCaptured = getString("gameState.greenFlagCaptured")
    )

    private fun Map<*, *>.toActivePlayer() = ActivePlayer(text("id"), flag("hasLost"))

    private fun Map<*, *>.toBattle() = Battle(
        battleID = text("battleID"),
        state = enumOf(text("state"), BattleState.StandBy),
        winner = text("winner"),
        players = maps(get("players")).map { BattlingPlayer(it.text("id"), it.flag("ready")) },
        winnerID = text("winnerID"),
        multiplayer = flag("multiplayer"),
        countdownEndsAt = (get("countdownEndsAt") as? Number)?.toLong(),
        expiresAt = (get("expiresAt") as? Number)?.toLong()
    )

    private fun BattleGame.toFields(): Map<String, Any?> = mapOf(
        "redPlayers" to redPlayers.map { it.toFields() },
        "greenPlayers" to greenPlayers.map { it.toFields() },
        "battles" to battles.map { it.toFields() },
        "gameState.redFlagCaptured" to redFlagCaptured,
        "gameState.greenFlagCaptured" to greenFlagCaptured
    )

    private fun ActivePlayer.toFields() = mapOf("id" to id, "hasLost" to hasLost)

    private fun Battle.toFields() = mapOf(
        "battleID" to battleID,
        "state" to state.name,
        "winner" to winner,
        "players" to players.map { mapOf("id" to it.id, "ready" to it.ready) },
        "winnerID" to winnerID,
        "multiplayer" to multiplayer,
        "countdownEndsAt" to countdownEndsAt,
        "expiresAt" to expiresAt
    )

    private fun maps(value: Any?): List<Map<*, *>> = (value as? List<*>).orEmpty().filterIsInstance<Map<*, *>>()
    private fun Map<*, *>.text(key: String) = get(key) as? String ?: ""
    private fun Map<*, *>.flag(key: String) = get(key) as? Boolean ?: false
    private inline fun <reified T : Enum<T>> enumOf(name: String?, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default
}
