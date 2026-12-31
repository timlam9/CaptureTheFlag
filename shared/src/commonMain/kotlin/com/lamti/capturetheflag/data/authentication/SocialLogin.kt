package com.lamti.capturetheflag.data.authentication

enum class SocialProvider { Google, Apple }

/** The login with an account of another service. Each platform shows its own screens for it. */
interface SocialLogin {

    /** Empty until the login is set up in the Firebase console; the README has the steps. */
    val providers: List<SocialProvider>

    /** Logs in to Firebase. Returns the player's name, when the service tells it. */
    suspend fun logIn(provider: SocialProvider): String?

    /** Logs in again to the same account, which Firebase wants before it deletes it. */
    suspend fun confirm(provider: SocialProvider)

    /** Tells Apple that the account is gone. It needs the login of a [confirm] that has just happened. */
    suspend fun revokeAccess()

    /** Lets the player choose another account the next time. */
    suspend fun logOut()
}

/** The player closed the login of the service. */
class SocialLoginCancelledException : Exception("The login was cancelled")
