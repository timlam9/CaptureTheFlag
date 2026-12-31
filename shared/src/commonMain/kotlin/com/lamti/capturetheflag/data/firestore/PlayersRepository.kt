package com.lamti.capturetheflag.data.firestore

import kotlinx.coroutines.flow.emptyFlow
import com.lamti.capturetheflag.data.authentication.PlayerRaw
import com.lamti.capturetheflag.data.authentication.PlayerRaw.Companion.toRaw
import com.lamti.capturetheflag.domain.player.Player
import dev.gitlive.firebase.firestore.DocumentSnapshot
import dev.gitlive.firebase.firestore.FirebaseFirestore
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withContext

class PlayersRepository(
    private val firestore: FirebaseFirestore,
    private val ioDispatcher: CoroutineDispatcher
) {

    fun observePlayer(userID: String): Flow<Player> =
        if (userID.isBlank()) emptyFlow() else player(userID).snapshots.listenOnMainThread().mapNotNull { it.toPlayer() }

    suspend fun getPlayer(userID: String): Player? = withContext(ioDispatcher) {
        if (userID.isBlank()) return@withContext null
        try {
            player(userID).get().toPlayer()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.e("Get player error: ${e.message}")
            null
        }
    }

    /** Null when there is no answer. */
    suspend fun hasPlayer(userID: String): Boolean? = withContext(ioDispatcher) {
        if (userID.isBlank()) return@withContext null
        try {
            player(userID).get().exists
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.e("Find player error: ${e.message}")
            null
        }
    }

    suspend fun updatePlayer(player: Player): Boolean = withContext(ioDispatcher) {
        try {
            player(player.userID).set(PlayerRaw.serializer(), player.toRaw(), merge = true)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.e("Update player error: ${e.message}")
            false
        }
    }

    suspend fun deletePlayer(userID: String): Boolean = withContext(ioDispatcher) {
        if (userID.isBlank()) return@withContext false
        try {
            player(userID).delete()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.e("Delete player error: ${e.message}")
            false
        }
    }

    private fun player(userID: String) = firestore.collection(COLLECTION_PLAYERS).document(userID)

    private fun DocumentSnapshot.toPlayer(): Player? = if (exists) data(PlayerRaw.serializer()).toPlayer() else null

    private companion object {

        const val COLLECTION_PLAYERS = "players"
    }
}
