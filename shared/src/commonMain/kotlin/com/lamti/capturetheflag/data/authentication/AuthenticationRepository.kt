package com.lamti.capturetheflag.data.authentication

import com.lamti.capturetheflag.domain.player.AccountDeletion
import com.lamti.capturetheflag.domain.player.SocialLoginResult
import dev.gitlive.firebase.auth.EmailAuthProvider
import dev.gitlive.firebase.auth.FirebaseAuth
import dev.gitlive.firebase.auth.FirebaseAuthException
import dev.gitlive.firebase.auth.FirebaseAuthInvalidCredentialsException
import dev.gitlive.firebase.auth.FirebaseAuthUserCollisionException
import dev.gitlive.firebase.auth.FirebaseUser
import dev.gitlive.firebase.auth.code
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class AuthenticationRepository(
    private val auth: FirebaseAuth,
    private val socialLogin: SocialLogin,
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

    /** The second value is the player's name, when the service tells it. */
    suspend fun loginWith(provider: SocialProvider): Pair<SocialLoginResult, String?> = try {
        SocialLoginResult.LoggedIn to socialLogin.logIn(provider)
    } catch (e: CancellationException) {
        throw e
    } catch (e: SocialLoginCancelledException) {
        SocialLoginResult.Cancelled to null
    } catch (e: FirebaseAuthUserCollisionException) {
        SocialLoginResult.OtherLogin to null
    } catch (e: Exception) {
        Napier.e("Login with $provider error: ${e.message}")
        SocialLoginResult.Failed to null
    }

    suspend fun logout() {
        auth.signOut()
        socialLogin.logOut()
    }

    /** Null for an account with a password. */
    val socialProvider: SocialProvider?
        get() {
            val providers = auth.currentUser?.providerData.orEmpty().map { it.providerId }
            return when {
                // First, because Apple has to know about the deletion.
                APPLE_PROVIDER_ID in providers -> SocialProvider.Apple
                PASSWORD_PROVIDER_ID in providers -> null
                GOOGLE_PROVIDER_ID in providers -> SocialProvider.Google
                else -> null
            }
        }

    /**
     * Firebase deletes an account only after a recent login. Returns null when it is the player's.
     * @param password only for an account that has one.
     */
    suspend fun confirmLogin(password: String): AccountDeletion? =
        when (val provider = socialProvider) {
            null -> confirmPassword(password)
            else -> confirmSocialLogin(provider)
        }

    private suspend fun confirmSocialLogin(provider: SocialProvider): AccountDeletion? = try {
        socialLogin.confirm(provider)
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: SocialLoginCancelledException) {
        AccountDeletion.Cancelled
    } catch (e: Exception) {
        Napier.e("Confirm login error: ${e.message}")
        if ((e as? FirebaseAuthException)?.code == USER_MISMATCH) AccountDeletion.WrongAccount else AccountDeletion.Failed
    }

    private suspend fun confirmPassword(password: String): AccountDeletion? = withContext(ioDispatcher) {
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
            if (socialProvider == SocialProvider.Apple) socialLogin.revokeAccess()
            auth.currentUser?.delete()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.e("Delete user error: ${e.message}")
            false
        }
    }

    private companion object {

        const val APPLE_PROVIDER_ID = "apple.com"
        const val GOOGLE_PROVIDER_ID = "google.com"
        const val PASSWORD_PROVIDER_ID = "password"
        const val USER_MISMATCH = "ERROR_USER_MISMATCH"
    }
}
