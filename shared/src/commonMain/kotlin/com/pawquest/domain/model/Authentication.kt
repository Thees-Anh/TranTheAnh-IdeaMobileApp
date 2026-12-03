package com.pawquest.domain.model

data class UserAccount(
    val userId: String,
    val email: String?,
    val displayName: String,
    val petId: String,
    val petName: String,
    val coins: Long,
    val petXp: Long,
    /** How this identity can prove itself again (account deletion re-authentication). */
    val signInMethods: Set<SignInMethod> = setOf(SignInMethod.PASSWORD),
)

enum class SignInMethod { PASSWORD, GOOGLE }

/** A Google ID token obtained on the device; [rawNonce] is the unhashed nonce the token was issued for. */
class GoogleIdToken(val idToken: String, val rawNonce: String) {
    override fun toString() = "GoogleIdToken(redacted)"
}

/** Platform account picker for Google. Returns null when the person dismisses it. */
interface GoogleCredentialSource {
    suspend fun request(): GoogleIdToken?
}

sealed interface AuthenticationState {
    data object Restoring : AuthenticationState
    data object SignedOut : AuthenticationState
    data class SignedIn(val account: UserAccount) : AuthenticationState
    data class Unavailable(val message: String, val canRetry: Boolean) : AuthenticationState
}

enum class AuthFailure(val userMessage: String) {
    INVALID_CREDENTIALS("The email or password is incorrect."),
    EMAIL_NOT_CONFIRMED("Confirm your email before signing in."),
    WEAK_PASSWORD("Choose a stronger password and try again."),
    RATE_LIMITED("Too many attempts. Please wait a moment and try again."),
    NETWORK("We couldn't connect. Check your internet connection and try again."),
    SERVICE("Sign-in is temporarily unavailable. Please try again."),
    CONFIGURATION("Sign-in is unavailable in this build."),
    ACCOUNT("We couldn't prepare your account. Please try again."),
    INVALID_CODE("The code is incorrect or has expired. Request a new code."),
    SAME_PASSWORD("Choose a password different from your current one."),
    DELETION("We couldn't delete your account. Nothing was removed. Please try again."),
    GOOGLE("Google sign-in didn't work. Please try again or use your email."),
    GOOGLE_NO_ACCOUNT("Add a Google account to this device, then try again."),
    GOOGLE_WRONG_ACCOUNT("Choose the Google account you use for PawQuest."),
}

class AuthenticationException(val failure: AuthFailure) : Exception(failure.userMessage)
enum class RegistrationOutcome { SIGNED_IN, CONFIRM_EMAIL }
enum class LogoutOutcome { SIGNED_OUT, LOCAL_ONLY }
