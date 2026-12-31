package com.lamti.capturetheflag.domain.game

/** The part of a game that the battles read and change. The app and the server share it. */
data class BattleGame(
    val isStarted: Boolean,
    val battleMiniGame: BattleMiniGame,
    val multiplayerBattles: Boolean,
    val redPlayers: List<ActivePlayer>,
    val greenPlayers: List<ActivePlayer>,
    val battles: List<Battle>,
    val redFlagCaptured: String?,
    val greenFlagCaptured: String?
)

data class ActivePlayer(
    val id: String,
    val hasLost: Boolean
)

data class Battle(
    val battleID: String,
    val state: BattleState,
    val winner: String,
    val players: List<BattlingPlayer>,
    val winnerID: String = "",
    val multiplayer: Boolean = false,
    val countdownEndsAt: Long? = null,
    /** When an unfinished battle is cancelled, with nobody losing. Null for battles of older app versions. */
    val expiresAt: Long? = null
)

data class BattlingPlayer(
    val id: String,
    val ready: Boolean
)
