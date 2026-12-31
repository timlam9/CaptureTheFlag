package com.lamti.capturetheflag.data.authentication

import dev.gitlive.firebase.auth.AuthCredential
import dev.gitlive.firebase.auth.FirebaseAuth
import dev.gitlive.firebase.auth.GoogleAuthProvider
import dev.gitlive.firebase.auth.OAuthProvider
import dev.gitlive.firebase.auth.ios
import io.github.aakira.napier.Napier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** What Google or Apple answered. */
class SocialTokens(
    val idToken: String,
    /** Only from Google. */
    val accessToken: String?,
    /** Only from Apple. */
    val rawNonce: String?,
    /** Only from Apple. */
    val authorizationCode: String?,
    val name: String?
)

/** The part that is in Swift, because the libraries of Google and Apple are. */
interface SocialLoginScreens {

    /** Calls back with the tokens, or without them after an error, or when the player closed the screen. */
    fun open(provider: SocialProvider, completion: (tokens: SocialTokens?, isCancelled: Boolean) -> Unit)

    fun logOut()
}

/** @param screens null until the login is set up. */
internal class IosSocialLogin(private val auth: FirebaseAuth, private val screens: SocialLoginScreens?) : SocialLogin {

    // Apple's comes first on its own phones.
    override val providers: List<SocialProvider> =
        if (screens == null) emptyList() else listOf(SocialProvider.Apple, SocialProvider.Google)

    private var appleAuthorizationCode: String? = null

    override suspend fun logIn(provider: SocialProvider): String? {
        val tokens = open(provider)
        val user = auth.signInWithCredential(tokens.toCredential(provider)).user
        return tokens.name ?: user?.displayName
    }

    override suspend fun confirm(provider: SocialProvider) {
        val user = checkNotNull(auth.currentUser)
        val tokens = open(provider)
        user.reauthenticate(tokens.toCredential(provider))
        appleAuthorizationCode = tokens.authorizationCode
    }

    override suspend fun revokeAccess() {
        val code = appleAuthorizationCode ?: return
        appleAuthorizationCode = null
        suspendCancellableCoroutine { continuation ->
            auth.ios.revokeTokenWithAuthorizationCode(code) { error ->
                // The account is deleted anyway.
                if (error != null) Napier.e("Revoke Apple access error: ${error.localizedDescription}")
                continuation.resume(Unit)
            }
        }
    }

    override suspend fun logOut() {
        appleAuthorizationCode = null
        withContext(Dispatchers.Main) { screens?.logOut() }
    }

    private suspend fun open(provider: SocialProvider): SocialTokens = withContext(Dispatchers.Main) {
        val screens = checkNotNull(screens) { "The login is not set up" }
        suspendCancellableCoroutine { continuation ->
            screens.open(provider) { tokens, isCancelled ->
                when {
                    tokens != null -> continuation.resume(tokens)
                    isCancelled -> continuation.resumeWithException(SocialLoginCancelledException())
                    else -> continuation.resumeWithException(IllegalStateException("$provider didn't log in"))
                }
            }
        }
    }

    private fun SocialTokens.toCredential(provider: SocialProvider): AuthCredential = when (provider) {
        SocialProvider.Google -> GoogleAuthProvider.credential(idToken, accessToken)
        SocialProvider.Apple -> OAuthProvider.credential("apple.com", idToken = idToken, rawNonce = rawNonce)
    }
}
