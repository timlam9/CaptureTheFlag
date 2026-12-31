package com.lamti.capturetheflag.server

import com.lamti.capturetheflag.domain.game.Battle
import com.lamti.capturetheflag.domain.game.BattleGame
import com.lamti.capturetheflag.domain.game.BattleState
import com.lamti.capturetheflag.domain.game.BattleSynchronization
import com.lamti.capturetheflag.domain.game.BattlingPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.slf4j.LoggerFactory
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Applies the players' actions with the rules that the app has too, and starts or cancels the
 * battles on time by itself. The phones also ask for that with [tick], in case the server restarted.
 */
class BattleService(
    private val store: GameStore,
    private val scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis
) {

    private val logger = LoggerFactory.getLogger(BattleService::class.java)
    private val timers = ConcurrentHashMap<String, Job>()

    // One change of a game at a time. Simultaneous transactions on a document lock each other out in
    // Firestore, and retry after seconds. Games may share a lock, for the number of locks to be fixed.
    private val locks = List(64) { Mutex() }

    suspend fun challenge(gameID: String, playerID: String, opponentID: String): Boolean {
        val players = listOf(BattlingPlayer(playerID, false), BattlingPlayer(opponentID, false))
        val battle = Battle(UUID.randomUUID().toString(), BattleState.StandBy, winner = "", players = players)
        return change(gameID) { BattleSynchronization.add(it, battle, now()) }
    }

    suspend fun join(gameID: String, battleID: String, playerID: String): Boolean =
        change(gameID) { BattleSynchronization.join(it, battleID, playerID, now()) }

    suspend fun ready(gameID: String, battleID: String, playerID: String): Boolean =
        change(gameID) { BattleSynchronization.ready(it, battleID, playerID, now()) }

    suspend fun win(gameID: String, battleID: String, playerID: String): Boolean {
        val name = store.username(playerID)
        return change(gameID) { BattleSynchronization.finish(it, battleID, playerID, name) }
    }

    suspend fun acknowledge(gameID: String, battleID: String, playerID: String): Boolean {
        val name = store.username(playerID)
        return change(gameID) { BattleSynchronization.acknowledge(it, battleID, playerID, name) }
    }

    suspend fun leave(gameID: String, playerID: String): Boolean =
        change(gameID) { BattleSynchronization.leave(it, playerID) }

    suspend fun tick(gameID: String, battleID: String): Boolean =
        change(gameID) { BattleSynchronization.tick(it, battleID, now()) }

    private suspend fun change(gameID: String, transition: (BattleGame) -> BattleGame?): Boolean {
        val lock = locks[gameID.hashCode().mod(locks.size)]
        val updated = lock.withLock { store.change(gameID, transition) } ?: return false
        updated.battles.forEach { schedule(gameID, it) }
        return true
    }

    private fun schedule(gameID: String, battle: Battle) {
        val due = when (battle.state) {
            BattleState.StandBy -> battle.countdownEndsAt ?: battle.expiresAt
            BattleState.Started -> battle.expiresAt
            BattleState.Over -> null
        }
        val timer = due?.let {
            scope.launch {
                delay((it - now()).coerceAtLeast(0) + 1)
                timers.remove(battle.battleID, coroutineContext[Job])
                try {
                    val changed = tick(gameID, battle.battleID)
                    logger.info("The time of battle {} ended: {}", battle.battleID, if (changed) "updated" else "nothing to do")
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logger.warn("The timer of battle {} failed. The phones will ask again.", battle.battleID, e)
                }
            }
        }
        val previous = if (timer == null) timers.remove(battle.battleID) else timers.put(battle.battleID, timer)
        previous?.cancel()
    }
}
