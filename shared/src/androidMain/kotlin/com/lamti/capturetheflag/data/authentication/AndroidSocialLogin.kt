package com.lamti.capturetheflag.data.authentication

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthCredential
import com.google.firebase.auth.OAuthProvider
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/** Google through the phone's own list of accounts, and Apple through its web page. */
class AndroidSocialLogin(private val context: Context) : SocialLogin {

    /** Set for as long as there is one: the login opens on top of it. */
    var activity: Activity? = null

    // It comes from google-services.json, and only while the login with Google is on in the Firebase console.
    @SuppressLint("DiscouragedApi")
    private val webClientID: String? = context.resources
        .getIdentifier("default_web_client_id", "string", context.packageName)
        .takeIf { it != 0 }
        ?.let(context::getString)

    override val providers: List<SocialProvider> =
        if (webClientID == null) emptyList() else SocialProvider.entries.filter { it != SocialProvider.Apple || APPLE_LOGIN }

    private val auth get() = FirebaseAuth.getInstance()

    private var appleAccessToken: String? = null

    override suspend fun logIn(provider: SocialProvider): String? = open { activity ->
        when (provider) {
            SocialProvider.Google -> auth.signInWithCredential(googleCredential(activity)).await()
            SocialProvider.Apple -> auth.startActivityForSignInWithProvider(activity, appleProvider()).await()
        }.user?.displayName
    }

    override suspend fun confirm(provider: SocialProvider): Unit = open { activity ->
        val user = checkNotNull(auth.currentUser)
        when (provider) {
            SocialProvider.Google -> user.reauthenticate(googleCredential(activity)).await()
            SocialProvider.Apple -> {
                val result = user.startActivityForReauthenticateWithProvider(activity, appleProvider()).await()
                appleAccessToken = (result.credential as? OAuthCredential)?.accessToken
            }
        }
    }

    override suspend fun revokeAccess() {
        val token = appleAccessToken ?: return
        appleAccessToken = null
        try {
            auth.revokeAccessToken(token).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The account is deleted anyway.
            Napier.e("Revoke Apple access error: ${e.message}")
        }
    }

    override suspend fun logOut() {
        appleAccessToken = null
        if (webClientID == null) return
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: ClearCredentialException) {
            Napier.e("Clear credentials error: ${e.message}")
        }
    }

    private suspend fun <T> open(action: suspend (Activity) -> T): T = withContext(Dispatchers.Main) {
        try {
            action(checkNotNull(activity) { "There is no screen to log in from" })
        } catch (e: GetCredentialCancellationException) {
            throw SocialLoginCancelledException()
        } catch (e: FirebaseAuthException) {
            throw if (e.errorCode == WEB_LOGIN_CLOSED) SocialLoginCancelledException() else e
        }
    }

    private suspend fun googleCredential(activity: Activity): AuthCredential {
        val option = GetSignInWithGoogleOption.Builder(checkNotNull(webClientID)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = CredentialManager.create(context).getCredential(activity, request).credential
        check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
        return GoogleAuthProvider.getCredential(GoogleIdTokenCredential.createFrom(credential.data).idToken, null)
    }

    private fun appleProvider(): OAuthProvider =
        OAuthProvider.newBuilder("apple.com").setScopes(listOf("email", "name")).build()

    private companion object {

        /** Set it to true once the login with Apple is on in the Firebase console. */
        const val APPLE_LOGIN = false
        const val WEB_LOGIN_CLOSED = "ERROR_WEB_CONTEXT_CANCELED"
    }
}
