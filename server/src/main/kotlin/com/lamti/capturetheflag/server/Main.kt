package com.lamti.capturetheflag.server

import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.cloud.FirestoreClient
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext

fun main() {
    // The service account's JSON, or else the file that GOOGLE_APPLICATION_CREDENTIALS points to.
    val credentials = System.getenv("FIREBASE_SERVICE_ACCOUNT")?.takeIf { it.isNotBlank() }
        ?.let { GoogleCredentials.fromStream(it.byteInputStream()) }
        ?: GoogleCredentials.getApplicationDefault()
    val firebase = FirebaseApp.initializeApp(FirebaseOptions.builder().setCredentials(credentials).build())
    val auth = FirebaseAuth.getInstance(firebase)
    val battles = BattleService(
        store = FirestoreGameStore(FirestoreClient.getFirestore(firebase)),
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    )
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080

    embeddedServer(Netty, port = port) {
        battleServer(battles) { token ->
            withContext(Dispatchers.IO) { runCatching { auth.verifyIdToken(token).uid }.getOrNull() }
        }
    }.start(wait = true)
}
