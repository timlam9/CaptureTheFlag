package com.lamti.capturetheflag.data.battle

import com.google.firebase.auth.FirebaseAuth
import com.lamti.capturetheflag.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import timber.log.Timber
import java.net.HttpURLConnection
import java.net.URL

/**
 * The server that decides the battles. It writes the outcome to Firestore, where the app already
 * listens. Free hosts put it to sleep, so it is only asked while it is known to be awake.
 */
class BattleServer(
    private val auth: FirebaseAuth,
    private val ioDispatcher: CoroutineDispatcher,
    private val baseUrl: String = BuildConfig.BATTLE_SERVER_URL.trimEnd('/')
) {

    @Volatile private var isAwake = false

    /** Waking up may take a minute. */
    suspend fun wakeUp(): Boolean {
        if (baseUrl.isEmpty()) return false
        isAwake = request("GET", "/health", readTimeout = WAKE_UP_TIMEOUT) == HttpURLConnection.HTTP_OK
        return isAwake
    }

    /** Null means that the server didn't answer, and not that it rejected the action. */
    suspend fun act(gameID: String, action: String, body: Map<String, String> = emptyMap()): Boolean? {
        if (baseUrl.isEmpty() || !isAwake) return null
        val token = try {
            auth.currentUser?.getIdToken(false)?.await()?.token
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } ?: return null
        return when (request("POST", "/games/$gameID/$action", token, JSONObject(body).toString())) {
            HttpURLConnection.HTTP_OK -> true
            HttpURLConnection.HTTP_CONFLICT -> false
            else -> {
                isAwake = false
                null
            }
        }
    }

    private suspend fun request(
        method: String,
        path: String,
        token: String? = null,
        body: String? = null,
        readTimeout: Int = ACTION_TIMEOUT
    ): Int? = withContext(ioDispatcher) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(baseUrl + path).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = ACTION_TIMEOUT
                this.readTimeout = readTimeout
                if (token != null) setRequestProperty("Authorization", "Bearer $token")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    outputStream.use { it.write(body.toByteArray()) }
                }
            }
            connection.responseCode
        } catch (e: Exception) {
            Timber.w("The battle server didn't answer: ${e.message}")
            null
        } finally {
            connection?.disconnect()
        }
    }

    private companion object {

        const val ACTION_TIMEOUT = 5_000
        const val WAKE_UP_TIMEOUT = 90_000
    }
}
