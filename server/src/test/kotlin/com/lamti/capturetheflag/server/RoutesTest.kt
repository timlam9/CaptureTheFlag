package com.lamti.capturetheflag.server

import com.lamti.capturetheflag.domain.game.ActivePlayer
import com.lamti.capturetheflag.domain.game.BattleGame
import com.lamti.capturetheflag.domain.game.BattleMiniGame
import com.lamti.capturetheflag.domain.game.BattleState
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RoutesTest {

    private class MemoryStore(var game: BattleGame) : GameStore {
        override suspend fun change(gameID: String, transition: (BattleGame) -> BattleGame?): BattleGame? =
            if (gameID == "game") transition(game)?.also { game = it } else null
        override suspend fun username(playerID: String) = playerID
    }

    private val store = MemoryStore(
        BattleGame(true, BattleMiniGame.TapTheFlag, false,
            listOf(ActivePlayer("red", false)), listOf(ActivePlayer("green", false)), emptyList(), "green", null)
    )
    private val time = TestCoroutineScheduler()
    private val battles = BattleService(
        store, CoroutineScope(SupervisorJob() + StandardTestDispatcher(time)), now = { time.currentTime }
    )

    private fun server(test: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
        application { battleServer(battles) { token -> token.removePrefix("token-").takeIf { it != token } } }
        test()
    }

    private suspend fun ApplicationTestBuilder.act(player: String, path: String, body: String? = null) =
        client.post("/games/$path") {
            header("Authorization", "Bearer token-$player")
            if (body != null) {
                header("Content-Type", "application/json")
                setBody(body)
            }
        }.status

    private suspend fun ApplicationTestBuilder.challenge() =
        act("red", "game/battles", """{"opponentID":"green"}""")

    @Test fun aWholeDuel() = server {
        assertEquals(HttpStatusCode.OK, challenge())
        val id = store.game.battles.single().battleID
        assertEquals(HttpStatusCode.OK, act("red", "game/battles/$id/ready"))
        assertEquals(HttpStatusCode.Conflict, act("red", "game/battles/$id/win"))
        assertEquals(HttpStatusCode.OK, act("green", "game/battles/$id/ready"))
        assertEquals(HttpStatusCode.OK, act("red", "game/battles/$id/win"))
        assertTrue(store.game.greenPlayers.single().hasLost)
        assertEquals(null, store.game.redFlagCaptured)
        assertEquals(HttpStatusCode.OK, act("green", "game/battles/$id/acknowledge"))
        assertEquals(HttpStatusCode.OK, act("red", "game/battles/$id/acknowledge"))
        assertTrue(store.game.battles.isEmpty())
    }

    @Test fun theActionsOfAGameRunOneAtATime() = runTest {
        var running = 0
        var most = 0
        val slowStore = object : GameStore {
            override suspend fun change(gameID: String, transition: (BattleGame) -> BattleGame?): BattleGame? {
                most = maxOf(most, ++running)
                delay(100)
                running--
                return null
            }
            override suspend fun username(playerID: String) = playerID
        }
        val service = BattleService(slowStore, backgroundScope)
        List(4) { launch { service.leave("game", "player$it") } }.joinAll()
        assertEquals(1, most)
    }

    @Test fun theServerCancelsAnAbandonedDuelByItself() = server {
        challenge()
        time.advanceTimeBy(59_000); time.runCurrent()
        assertEquals(1, store.game.battles.size)
        time.advanceTimeBy(2_000); time.runCurrent()
        assertTrue(store.game.battles.isEmpty())
        assertTrue(store.game.redPlayers.none { it.hasLost } && store.game.greenPlayers.none { it.hasLost })
    }

    @Test fun theServerStartsAndThenCancelsAMultiplayerBattleByItself() = server {
        store.game = store.game.copy(multiplayerBattles = true)
        challenge()
        val id = store.game.battles.single().battleID
        act("red", "game/battles/$id/ready")
        assertEquals(HttpStatusCode.Conflict, act("red", "game/battles/$id/tick"))
        time.advanceTimeBy(11_000); time.runCurrent()
        assertEquals(BattleState.Started, store.game.battles.single().state)
        time.advanceTimeBy(121_000); time.runCurrent()
        assertTrue(store.game.battles.isEmpty())
    }

    @Test fun onlySignedInParticipantsCanAct() = server {
        challenge()
        val id = store.game.battles.single().battleID
        assertEquals(HttpStatusCode.Unauthorized, client.post("/games/game/battles/$id/ready").status)
        assertEquals(HttpStatusCode.Unauthorized,
            client.post("/games/game/battles/$id/ready") { header("Authorization", "Bearer forged") }.status)
        assertEquals(HttpStatusCode.Conflict, act("stranger", "game/battles/$id/ready"))
        assertEquals(HttpStatusCode.Conflict, act("stranger", "game/battles", """{"opponentID":"green"}"""))
    }

    @Test fun badRequestsAreRefused() = server {
        assertEquals(HttpStatusCode.OK, client.get("/health").status)
        assertEquals(HttpStatusCode.BadRequest, act("red", "game/battles", "{}"))
        assertEquals(HttpStatusCode.BadRequest, act("red", "a%2Fb/leave"))
        assertEquals(HttpStatusCode.Conflict, act("red", "missing/leave"))
    }
}
