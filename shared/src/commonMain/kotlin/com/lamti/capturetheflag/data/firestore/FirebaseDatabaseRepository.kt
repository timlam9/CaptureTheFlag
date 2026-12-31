package com.lamti.capturetheflag.data.firestore

import dev.gitlive.firebase.database.DataSnapshot
import com.lamti.capturetheflag.data.firestore.GamePlayerRaw.Companion.toRaw
import com.lamti.capturetheflag.domain.game.GamePlayer
import dev.gitlive.firebase.database.DatabaseReference
import dev.gitlive.firebase.database.FirebaseDatabase
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FirebaseDatabaseRepository(
    private val database: FirebaseDatabase,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher
) {

    /** Doesn't wait for the server, which only answers when there is a connection. */
    fun updateGamePlayer(gameID: String, player: GamePlayer) {
        scope.launch(ioDispatcher) {
            write("Update game player") {
                game(gameID).child(player.id).setValue(GamePlayerRaw.serializer(), player.toRaw())
            }
        }
    }

    fun observePlayersPosition(gameID: String): Flow<List<GamePlayer>> = game(gameID).valueEvents.listenOnMainThread()
        .map { snapshot -> snapshot.children.mapNotNull { it.toGamePlayer() } }
        .conflate()

    suspend fun deleteGamePlayer(gameID: String, userID: String): Boolean = withContext(ioDispatcher) {
        write("Delete game player") { game(gameID).child(userID).removeValue() }
    }

    suspend fun deleteGame(gameID: String): Boolean = withContext(ioDispatcher) {
        write("Delete game") { game(gameID).removeValue() }
    }

    // A broken entry must not hide the other players.
    private fun DataSnapshot.toGamePlayer(): GamePlayer? = try {
        value(GamePlayerRaw.serializer()).toGamePlayer()
    } catch (e: Exception) {
        Napier.e("Read game player error: ${e.message}")
        null
    }

    private fun game(gameID: String): DatabaseReference = database.reference(DATABASE_REFERENCE).child(gameID)

    private suspend fun write(name: String, action: suspend () -> Unit): Boolean = try {
        action()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Napier.e("$name error: ${e.message}")
        false
    }

    private companion object {

        const val DATABASE_REFERENCE = "root"
    }
}
