package com.lamti.capturetheflag.data.battle

import dev.gitlive.firebase.auth.FirebaseAuth
import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.timeout
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlin.concurrent.Volatile

/** The address of the battle server. Empty keeps the battles on the phones. */
const val BATTLE_SERVER_URL = "https://capture-the-flag-battles.onrender.com"

/**
 * The server that decides the battles. It writes the outcome to Firestore, where the app already
 * listens. Free hosts put it to sleep, so it is only asked while it is known to be awake.
 */
class BattleServer(
    private val auth: FirebaseAuth,
    private val ioDispatcher: CoroutineDispatcher,
    private val baseUrl: String = BATTLE_SERVER_URL
) {

    private val client = HttpClient {
        install(HttpTimeout)
        expectSuccess = false
    }

    @Volatile private var isAwake = false

    /** Waking up may take a minute. */
    suspend fun wakeUp(): Boolean {
        if (baseUrl.isEmpty()) return false
        isAwake = request(HttpMethod.Get, "/health", timeout = WAKE_UP_TIMEOUT) == HttpStatusCode.OK
        return isAwake
    }

    /** Null means that the server didn't answer, and not that it rejected the action. */
    suspend fun act(gameID: String, action: String, body: Map<String, String> = emptyMap()): Boolean? {
        if (baseUrl.isEmpty() || !isAwake) return null
        val token = try {
            auth.currentUser?.getIdToken(false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } ?: return null
        return when (request(HttpMethod.Post, "/games/$gameID/$action", token, Json.encodeToString(body))) {
            HttpStatusCode.OK -> true
            HttpStatusCode.Conflict -> false
            else -> {
                isAwake = false
                null
            }
        }
    }

    private suspend fun request(
        method: HttpMethod,
        path: String,
        token: String? = null,
        body: String? = null,
        timeout: Long = ACTION_TIMEOUT
    ): HttpStatusCode? = withContext(ioDispatcher) {
        try {
            client.request(baseUrl + path) {
                this.method = method
                timeout {
                    connectTimeoutMillis = ACTION_TIMEOUT
                    requestTimeoutMillis = timeout
                    socketTimeoutMillis = timeout
                }
                if (token != null) bearerAuth(token)
                if (body != null) {
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }
            }.status
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.w("The battle server didn't answer: ${e.message}")
            null
        }
    }

    private companion object {

        const val ACTION_TIMEOUT = 5_000L
        const val WAKE_UP_TIMEOUT = 90_000L
    }
}
