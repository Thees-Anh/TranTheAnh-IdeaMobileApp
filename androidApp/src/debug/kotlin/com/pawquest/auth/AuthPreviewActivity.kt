package com.pawquest.auth

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import com.pawquest.BuildConfig
import com.pawquest.PawQuestTheme
import com.pawquest.domain.model.AuthenticationState
import com.pawquest.presentation.auth.AuthActionState
import com.pawquest.presentation.auth.AuthenticationScreen
import com.pawquest.presentation.components.LegalLinks
import com.pawquest.presentation.components.LocalLegalLinks

/**
 * Debug-only preview of the signed-out screen with no-op callbacks, so the layout can be checked without
 * signing the emulator's account out. Never submits credentials or calls the backend.
 */
class AuthPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(LocalLegalLinks provides LegalLinks(BuildConfig.PRIVACY_POLICY_URL, BuildConfig.ACCOUNT_DELETION_URL)) {
                PawQuestTheme {
                    AuthenticationScreen(
                        state = AuthenticationState.SignedOut,
                        action = AuthActionState(),
                        onSubmit = { _, _, _, _ -> }, onRetry = {}, onLogout = {}, onClearMessages = {},
                        onGoogleSignIn = {},
                    )
                }
            }
        }
    }
}
