package com.lamti.capturetheflag.data.authentication

import dev.gitlive.firebase.auth.FirebaseAuth
import dev.gitlive.firebase.auth.FirebaseUser
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class AuthenticationRepository(
    private val auth: FirebaseAuth,
    private val ioDispatcher: CoroutineDispatcher
) {

    fun getCurrentUser(): FirebaseUser? = auth.currentUser

    suspend fun registerUser(email: String, password: String): String? = withContext(ioDispatcher) {
        try {
            auth.createUserWithEmailAndPassword(email, password).user?.uid
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.e("Authentication error: ${e.message}")
            null
        }
    }

    suspend fun loginUser(email: String, password: String): Boolean = withContext(ioDispatcher) {
        try {
            auth.signInWithEmailAndPassword(email, password)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.e("Login error: ${e.message}")
            false
        }
    }

    suspend fun logout() = auth.signOut()
}
