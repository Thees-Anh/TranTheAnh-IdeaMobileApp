package com.pawquest

import android.app.Activity
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.pawquest.domain.model.AuthFailure
import com.pawquest.domain.model.AuthenticationException
import com.pawquest.domain.model.GoogleCredentialSource
import com.pawquest.domain.model.GoogleIdToken
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.CancellationException

/**
 * "Sign in with Google" through Android Credential Manager. The ID token is exchanged with
 * Supabase (Google provider); Firebase Auth is not involved.
 *
 * A fresh random nonce is generated per request: Google embeds its SHA-256 in the token and
 * Supabase checks it against the raw value, so a captured token cannot be replayed.
 */
class CredentialManagerGoogleSignIn(
    private val activity: Activity,
    private val webClientId: String,
) : GoogleCredentialSource {
    override suspend fun request(): GoogleIdToken? {
        // Play services reports a missing connection as a cancelled sign-in; say what really happened.
        if (!online()) throw AuthenticationException(AuthFailure.NETWORK)
        val rawNonce = ByteArray(32).also(SecureRandom()::nextBytes).toHex()
        val hashedNonce = MessageDigest.getInstance("SHA-256").digest(rawNonce.toByteArray()).toHex()
        val option = GetSignInWithGoogleOption.Builder(webClientId).setNonce(hashedNonce).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val credential = CredentialManager.create(activity).getCredential(activity, request).credential
            if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                throw AuthenticationException(AuthFailure.GOOGLE)
            }
            GoogleIdToken(GoogleIdTokenCredential.createFrom(credential.data).idToken, rawNonce)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: GetCredentialCancellationException) {
            if (!online()) throw AuthenticationException(AuthFailure.NETWORK)
            null
        } catch (_: NoCredentialException) {
            throw AuthenticationException(AuthFailure.GOOGLE_NO_ACCOUNT)
        } catch (known: AuthenticationException) {
            throw known
        } catch (error: Exception) {
            // Type only: credential errors can carry account details.
            Log.w("PawQuestAuth", "Google credential failed: ${(error as? GetCredentialException)?.type ?: error::class.simpleName}")
            throw AuthenticationException(AuthFailure.GOOGLE)
        }
    }

    private fun online(): Boolean {
        val connectivity = activity.getSystemService(ConnectivityManager::class.java) ?: return true
        val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    companion object {
        /** Null when the build has no Web client ID, which hides every Google button. */
        fun createOrNull(activity: Activity): GoogleCredentialSource? =
            BuildConfig.GOOGLE_WEB_CLIENT_ID.takeIf { it.endsWith(".apps.googleusercontent.com") }
                ?.let { CredentialManagerGoogleSignIn(activity, it) }
    }
}

private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
