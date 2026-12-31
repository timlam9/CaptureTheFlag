package com.lamti.capturetheflag.domain.game

import kotlin.time.Clock
import com.lamti.capturetheflag.domain.player.Team

/** Pure transitions for use inside a game transaction. Null rejects the operation. */
object BattleSynchronization {

    const val COUNTDOWN_MILLIS = 10_000L

    // An unfinished battle is cancelled after these, so that nobody stays stuck in it.
    const val READY_TIMEOUT_MILLIS = 60_000L
    const val REAL_LIFE_DUEL_TIMEOUT_MILLIS = 5 * 60_000L
    const val STARTED_TIMEOUT_MILLIS = 2 * 60_000L

    fun isExpired(battle: Battle, now: Long): Boolean =
        battle.state != BattleState.Over && battle.expiresAt?.let { now >= it } == true

    /** Starts or cancels the battle if its time has come. */
    fun tick(game: BattleGame, battleID: String, now: Long): BattleGame? {
        val battle = game.battles.firstOrNull { it.battleID == battleID } ?: return game
        val countdownEndsAt = battle.countdownEndsAt
        return when {
            isExpired(battle, now) -> expire(game, battleID, now)
            battle.state == BattleState.Started -> game
            countdownEndsAt == null || now < countdownEndsAt -> null
            else -> battle.players.firstOrNull()?.let { start(game, battleID, it.id, now) }
        }
    }

    /** Cancels a battle that ran out of time. Nobody loses. */
    fun expire(game: BattleGame, battleID: String, now: Long): BattleGame? {
        val battle = game.battles.firstOrNull { it.battleID == battleID } ?: return game
        if (!isExpired(battle, now)) return null
        return game.copy(battles = game.battles.filterNot { it.battleID == battleID })
    }

    fun join(current: BattleGame, battleID: String, playerID: String, now: Long): BattleGame? {
        val game = current.withoutExpiredBattles(now)
        val battle = game.battles.firstOrNull { it.battleID == battleID } ?: return null
        if (!battle.multiplayer ||
            !game.isStarted || battle.state != BattleState.StandBy ||
            battle.countdownEndsAt?.let { now >= it } == true
        ) return null
        if (battle.players.any { it.id == playerID }) return game
        val red = game.redPlayers.filterNot { it.hasLost }.map { it.id }.toSet()
        val green = game.greenPlayers.filterNot { it.hasLost }.map { it.id }.toSet()
        if (playerID.isBlank() || (playerID in red) == (playerID in green) ||
            game.battles.any { it.players.any { player -> player.id == playerID } }
        ) return null
        return game.replaceBattle(battle.copy(
            players = battle.players + BattlingPlayer(playerID, false),
            countdownEndsAt = battle.countdownEndsAt?.let { now + COUNTDOWN_MILLIS },
            expiresAt = if (battle.countdownEndsAt == null) now + READY_TIMEOUT_MILLIS
            else now + COUNTDOWN_MILLIS + STARTED_TIMEOUT_MILLIS
        ))
    }

    fun start(game: BattleGame, battleID: String, playerID: String, now: Long): BattleGame? {
        val battle = game.battles.firstOrNull { it.battleID == battleID } ?: return null
        if (!game.isStarted || !battle.multiplayer ||
            battle.players.none { it.id == playerID }
        ) return null
        if (battle.state == BattleState.Started) return game
        val deadline = battle.countdownEndsAt ?: return null
        if (battle.state != BattleState.StandBy || now < deadline) return null
        return game.replaceBattle(battle.copy(
            state = BattleState.Started,
            expiresAt = now + STARTED_TIMEOUT_MILLIS
        ))
    }

    fun add(current: BattleGame, battle: Battle, now: Long = Clock.System.now().toEpochMilliseconds()): BattleGame? {
        val game = current.withoutExpiredBattles(now)
        if (!game.isStarted || battle.battleID.isBlank() ||
            battle.state != BattleState.StandBy || battle.winner.isNotEmpty() ||
            battle.winnerID.isNotEmpty() || battle.players.size != 2 ||
            battle.players.any { it.id.isBlank() || it.ready }
        ) return null

        val participants = battle.players.map { it.id }.toSet()
        if (participants.size != 2) return null
        val red = game.redPlayers.filterNot { it.hasLost }.map { it.id }.toSet()
        val green = game.greenPlayers.filterNot { it.hasLost }.map { it.id }.toSet()
        if (participants.any { (it in red) == (it in green) } ||
            participants.count { it in red } != 1
        ) return null

        if (battle.countdownEndsAt != null) return null
        // A new challenge against a lobby participant joins that lobby instead.
        if (game.multiplayerBattles) {
            val lobby = game.battles.firstOrNull { existing ->
                existing.players.any { it.id in participants }
            }
            if (lobby != null) {
                var joined = game
                for (participant in participants) {
                    joined = join(joined, lobby.battleID, participant, now) ?: return null
                }
                return joined
            }
        }
        // A reciprocal challenge may have a different ID and reversed player order.
        if (game.battles.any {
                it.state != BattleState.Over && it.players.map { player -> player.id }.toSet() == participants
            }
        ) return game
        if (game.battles.any {
                it.battleID == battle.battleID || it.players.any { player -> player.id in participants }
            }
        ) return null
        return game.copy(battles = game.battles + battle.copy(
            multiplayer = game.multiplayerBattles,
            expiresAt = now + if (game.battleMiniGame == BattleMiniGame.None && !game.multiplayerBattles)
                REAL_LIFE_DUEL_TIMEOUT_MILLIS else READY_TIMEOUT_MILLIS
        ))
    }

    fun ready(game: BattleGame, battleID: String, playerID: String, now: Long = Clock.System.now().toEpochMilliseconds()): BattleGame? {
        val battle = game.battles.firstOrNull { it.battleID == battleID } ?: return null
        if (battle.players.none { it.id == playerID }) return null
        return when (battle.state) {
            BattleState.Over -> null
            BattleState.Started -> game
            BattleState.StandBy -> {
                if (battle.multiplayer) {
                    if (battle.countdownEndsAt?.let { now >= it } == true) {
                        return start(game, battleID, playerID, now)
                    }
                    if (battle.players.first { it.id == playerID }.ready) return game
                    return game.replaceBattle(battle.copy(
                        players = battle.players.map { if (it.id == playerID) it.copy(ready = true) else it },
                        countdownEndsAt = now + COUNTDOWN_MILLIS,
                        expiresAt = now + COUNTDOWN_MILLIS + STARTED_TIMEOUT_MILLIS
                    ))
                }
                val players = battle.players.map { if (it.id == playerID) it.copy(ready = true) else it }
                val starts = players.size == 2 && players.map { it.id }.distinct().size == 2 &&
                    players.all { it.ready }
                game.replaceBattle(battle.copy(
                    players = players,
                    state = if (starts) BattleState.Started else BattleState.StandBy,
                    expiresAt = if (starts) now + STARTED_TIMEOUT_MILLIS else battle.expiresAt
                ))
            }
        }
    }

    /** The first claim wins. The opponents in the battle are out at once; the winner's teammates are not. */
    fun finish(game: BattleGame, battleID: String, playerID: String, winnerName: String): BattleGame? {
        val battle = game.battles.firstOrNull { it.battleID == battleID } ?: return null
        if (battle.players.none { it.id == playerID }) return null
        if (battle.state == BattleState.Over) return game
        if (battle.state != BattleState.Started || winnerName.isBlank()) return null
        return game.replaceBattle(battle.copy(
            state = BattleState.Over,
            winner = winnerName,
            winnerID = playerID
        )).eliminate(battle.players.map { it.id }.filter { game.areOpponents(playerID, it) }.toSet())
    }

    fun acknowledge(game: BattleGame, battleID: String, playerID: String, playerName: String): BattleGame? {
        val battle = game.battles.firstOrNull { it.battleID == battleID } ?: return game
        // The caller may already have acknowledged while the opponent remains reserved.
        if (battle.players.none { it.id == playerID }) return game
        val outcome = if (game.battleMiniGame == BattleMiniGame.None && !battle.multiplayer) {
            when (battle.state) {
                BattleState.StandBy -> {
                    val opponent = battle.players.singleOrNull { it.id != playerID } ?: return null
                    battle.copy(state = BattleState.Over, winner = "", winnerID = opponent.id)
                }
                BattleState.Over -> battle
                BattleState.Started -> return null
            }
        } else {
            if (battle.state != BattleState.Over || battle.winner.isBlank()) return null
            battle
        }
        val lost = when {
            // The losers of a multiplayer battle are already out since it finished.
            battle.multiplayer && outcome.winnerID.isNotBlank() -> game.areOpponents(outcome.winnerID, playerID)
            outcome.winnerID.isNotBlank() -> outcome.winnerID != playerID
            game.battleMiniGame == BattleMiniGame.None -> outcome.winner != playerID
            else -> outcome.winner != playerName // Compatibility with existing name-only outcomes.
        }
        val remaining = outcome.copy(players = outcome.players.filterNot { it.id == playerID })
        val battles = game.battles.mapNotNull {
            if (it.battleID != battleID) it else remaining.takeIf { updated -> updated.players.isNotEmpty() }
        }
        if (!lost) return game.copy(battles = battles)
        return game.copy(battles = battles).eliminate(setOf(playerID))
    }

    fun leave(game: BattleGame, playerID: String): BattleGame = game.copy(
        redPlayers = game.redPlayers.filterNot { it.id == playerID },
        greenPlayers = game.greenPlayers.filterNot { it.id == playerID },
        // A multiplayer battle goes on for as long as both teams have someone in it.
        battles = game.battles.mapNotNull { battle ->
            when {
                battle.players.none { it.id == playerID } -> battle
                !battle.multiplayer -> null
                else -> battle.copy(players = battle.players.filterNot { it.id == playerID })
                    .takeIf { game.canGoOn(it) }
            }
        },
        redFlagCaptured = game.redFlagCaptured.takeUnless { it == playerID },
        greenFlagCaptured = game.greenFlagCaptured.takeUnless { it == playerID }
    )

    private fun BattleGame.canGoOn(battle: Battle): Boolean =
        if (battle.state == BattleState.Over) battle.players.isNotEmpty()
        else battle.players.map { teamOf(it.id) }.toSet().containsAll(listOf(Team.Red, Team.Green))

    private fun BattleGame.teamOf(playerID: String): Team = when {
        redPlayers.any { it.id == playerID } -> Team.Red
        greenPlayers.any { it.id == playerID } -> Team.Green
        else -> Team.Unknown
    }

    private fun BattleGame.areOpponents(first: String, second: String): Boolean {
        val teams = setOf(teamOf(first), teamOf(second))
        return teams == setOf(Team.Red, Team.Green)
    }

    /** Takes the players out of the game. They drop the flag that they carry. */
    private fun BattleGame.eliminate(playerIDs: Set<String>): BattleGame = copy(
        redPlayers = redPlayers.map { if (it.id in playerIDs) it.copy(hasLost = true) else it },
        greenPlayers = greenPlayers.map { if (it.id in playerIDs) it.copy(hasLost = true) else it },
        redFlagCaptured = redFlagCaptured.takeUnless { it in playerIDs },
        greenFlagCaptured = greenFlagCaptured.takeUnless { it in playerIDs }
    )

    private fun BattleGame.withoutExpiredBattles(now: Long): BattleGame =
        if (battles.none { isExpired(it, now) }) this
        else copy(battles = battles.filterNot { isExpired(it, now) })

    private fun BattleGame.replaceBattle(battle: Battle): BattleGame = copy(
        battles = battles.map { if (it.battleID == battle.battleID) battle else it }
    )
}
