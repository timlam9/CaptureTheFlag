package com.lamti.capturetheflag.data.authentication

import com.lamti.capturetheflag.domain.player.AccountDeletion
import dev.gitlive.firebase.auth.EmailAuthProvider
import dev.gitlive.firebase.auth.FirebaseAuth
import dev.gitlive.firebase.auth.FirebaseAuthInvalidCredentialsException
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

    /** Firebase deletes an account only after a recent login. Returns null when the password is right. */
    suspend fun confirmPassword(password: String): AccountDeletion? = withContext(ioDispatcher) {
        try {
            val user = auth.currentUser ?: return@withContext AccountDeletion.Failed
            val email = user.email ?: return@withContext AccountDeletion.Failed
            user.reauthenticate(EmailAuthProvider.credential(email, password))
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            AccountDeletion.WrongPassword
        } catch (e: Exception) {
            Napier.e("Confirm password error: ${e.message}")
            AccountDeletion.Failed
        }
    }

    suspend fun deleteUser(): Boolean = withContext(ioDispatcher) {
        try {
            auth.currentUser?.delete()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.e("Delete user error: ${e.message}")
            false
        }
    }
}
