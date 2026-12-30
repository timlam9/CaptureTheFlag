package com.lamti.capturetheflag.server

import com.google.cloud.firestore.FirestoreOptions
import com.google.cloud.firestore.GeoPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Runs with: firebase emulators:exec --only firestore --project demo-ctf "./gradlew test" */
@EnabledIfEnvironmentVariable(named = "FIRESTORE_EMULATOR_HOST", matches = ".+")
class FirestoreGameStoreTest {

    private val firestore = FirestoreOptions.newBuilder().setProjectId("demo-ctf").build().service
    private val gameID = UUID.randomUUID().toString()
    private val document = firestore.collection("games").document(gameID)
    private val battles = BattleService(FirestoreGameStore(firestore), CoroutineScope(Dispatchers.Default))

    private fun createGame(multiplayer: Boolean, vararg players: String) {
        for (id in players) {
            firestore.collection("players").document(id).set(mapOf("details" to mapOf("username" to "name-$id"))).get()
        }
        val (red, green) = players.partition { it.startsWith("red") }
        document.set(mapOf(
            "gameID" to gameID, "title" to "A title", "battleMiniGame" to "TapTheFlag", "multiplayerBattles" to multiplayer,
            "redPlayers" to red.map { mapOf("id" to it, "hasLost" to false) },
            "greenPlayers" to green.map { mapOf("id" to it, "hasLost" to false) },
            "gameState" to mapOf("state" to "Started", "redFlagCaptured" to "green1", "greenFlagCaptured" to null,
                "safehouse" to mapOf("position" to GeoPoint(37.9, 23.7)))
        )).get()
    }

    @Suppress("UNCHECKED_CAST")
    private fun list(field: String) = document.get().get().get(field) as List<Map<String, Any?>>
    private fun losers() = (list("redPlayers") + list("greenPlayers")).filter { it["hasLost"] == true }.map { it["id"] }

    @Test fun simultaneousActionsGiveOneBattleAndOneWinner() = runBlocking {
        repeat(5) {
            createGame(false, "red1", "green1")
            // Both players challenge, get ready and win at the same moment.
            val both = listOf("red1" to "green1", "green1" to "red1")
            both.map { (player, opponent) -> async(Dispatchers.IO) { battles.challenge(gameID, player, opponent) } }.awaitAll()
            val id = list("battles").single()["battleID"] as String
            val ready = both.map { (player, _) -> async(Dispatchers.IO) { battles.ready(gameID, id, player) } }.awaitAll()
            assertEquals(listOf(true, true), ready)
            assertEquals("Started", list("battles").single()["state"])
            both.map { (player, _) -> async(Dispatchers.IO) { battles.win(gameID, id, player) } }.awaitAll()
            val battle = list("battles").single()
            val winner = battle["winnerID"] as String
            assertEquals("name-$winner", battle["winner"])
            assertEquals(listOf<Any?>(both.first { it.first == winner }.second), losers())
            both.map { (player, _) -> async(Dispatchers.IO) { battles.acknowledge(gameID, id, player) } }.awaitAll()
            assertTrue(list("battles").isEmpty())
        }
    }

    @Test fun everyoneJoinsAtOnceAndOnlyTheOtherTeamLoses() = runBlocking {
        createGame(true, "red1", "red2", "red3", "green1", "green2", "green3")
        battles.challenge(gameID, "red1", "green1")
        val id = list("battles").single()["battleID"] as String
        val joined = listOf("red2", "red3", "green2", "green3")
            .map { async(Dispatchers.IO) { battles.join(gameID, id, it) } }.awaitAll()
        assertTrue(joined.all { it })
        assertEquals(6, (list("battles").single()["players"] as List<*>).size)
        assertTrue(battles.ready(gameID, id, "red1"))
        // The server starts it when the 10 seconds pass.
        kotlinx.coroutines.delay(11_500)
        assertEquals("Started", list("battles").single()["state"])
        assertTrue(battles.win(gameID, id, "red2"))
        assertEquals(setOf<Any?>("green1", "green2", "green3"), losers().toSet())
    }

    @Test fun theRestOfTheGameIsLeftAlone() = runBlocking {
        createGame(false, "red1", "green1")
        assertTrue(battles.leave(gameID, "green1"))
        val game = document.get().get()
        assertEquals("A title", game.getString("title"))
        assertEquals(GeoPoint(37.9, 23.7), game.getGeoPoint("gameState.safehouse.position"))
        assertEquals("Started", game.getString("gameState.state"))
        assertEquals(null, game.getString("gameState.redFlagCaptured"))
        assertTrue(list("greenPlayers").isEmpty())
    }
}
