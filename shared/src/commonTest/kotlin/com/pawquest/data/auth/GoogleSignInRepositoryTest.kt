package com.pawquest.data.auth

import com.pawquest.domain.model.*
import io.github.jan.supabase.annotations.SupabaseInternal
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.NoSessionFoundException
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.*
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.*
import kotlin.time.Duration.Companion.seconds

/** Google ID-token sign-in and Google re-authentication for deletion, against the real pinned SDK. */
@OptIn(SupabaseInternal::class, ExperimentalEncodingApi::class)
class GoogleSignInRepositoryTest {
    private class Store : SessionManager {
        var session: UserSession? = null
        override suspend fun saveSession(session: UserSession) { this.session = session }
        override suspend fun loadSession() = session ?: throw NoSessionFoundException()
        override suspend fun deleteSession() { session = null }
    }
    private val uid = "10000000-0000-0000-0000-000000000002"
    private val email = "player@example.invalid"
    private val user = """{"id":"$uid","aud":"authenticated","email":"$email","role":"authenticated",
        "app_metadata":{"provider":"google","providers":["google"]}}"""
    private val session = """{"access_token":"test.access.signature","refresh_token":"test-refresh-only","expires_in":3600,"token_type":"bearer","user":$user}"""
    private val account = """{"profile":{"id":"$uid","display_name":"Adventurer"},"pet":{"id":"cat-two","name":"Mochi","xp":0},"wallet":{"coins":0}}"""

    private fun idToken(email: String): String {
        val url = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
        return url.encode("""{"alg":"RS256"}""".encodeToByteArray()) + "." +
            url.encode("""{"iss":"https://accounts.google.com","email":"$email"}""".encodeToByteArray()) + ".sig"
    }

    @Test fun readsEmailClaimAndRejectsMalformedTokens() {
        assertEquals(email, googleTokenEmail(idToken(email)))
        assertNull(googleTokenEmail("not-a-jwt"))
        assertNull(googleTokenEmail("a.%%%.c"))
    }

    @Test fun mapsSupabaseProvidersToSignInMethods() {
        assertEquals(setOf(SignInMethod.GOOGLE), providerMethods(listOf("google")))
        assertEquals(setOf(SignInMethod.PASSWORD, SignInMethod.GOOGLE), providerMethods(listOf("email", "google")))
        assertEquals(setOf(SignInMethod.PASSWORD), providerMethods(emptyList()))
        assertEquals(setOf(SignInMethod.PASSWORD), providerMethods(listOf("apple")))
    }

    @Test fun googleSignInSendsNonceAndDeletionRefusesAnotherGoogleAccount() = runTest(timeout = 10.seconds) {
        val store = Store()
        val bodies = mutableListOf<String>()
        val paths = mutableListOf<String>()
        val client = createSupabaseClient("https://pawquest-test.supabase.co", "sb_publishable_test_only") {
            coroutineDispatcher = StandardTestDispatcher(testScheduler)
            httpEngine = MockEngine { request ->
                paths += request.url.encodedPath
                when (request.url.encodedPath) {
                    "/auth/v1/token" -> {
                        assertEquals("id_token", request.url.parameters["grant_type"])
                        bodies += request.body.toByteArray().decodeToString()
                        respond(session, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                    }
                    "/rest/v1/rpc/ensure_account" -> respond(account, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                    "/rest/v1/rpc/delete_my_account" -> respond("null", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                    else -> error("Unexpected request path")
                }
            }
            install(Auth) { sessionManager = store; codeVerifierCache = MemoryCodeVerifierCache(); autoSetupPlatform = false; alwaysAutoRefresh = false }
            install(Postgrest)
        }.also { it.auth.setSessionStatus(SessionStatus.NotAuthenticated()) }
        try {
            val repository = SupabaseAuthenticationRepository(client, backgroundScope)
            repository.state.first { it is AuthenticationState.SignedOut }

            repository.signInWithGoogle(GoogleIdToken(idToken(email), "raw-nonce-123"))
            val signedIn = repository.state.first { it is AuthenticationState.SignedIn } as AuthenticationState.SignedIn
            assertEquals(setOf(SignInMethod.GOOGLE), signedIn.account.signInMethods)
            assertTrue(bodies.single().contains("\"provider\":\"google\""))
            assertTrue(bodies.single().contains("\"nonce\":\"raw-nonce-123\""))

            // Picking a different Google account must not switch the session or delete anything.
            val wrong = assertFailsWith<AuthenticationException> {
                repository.deleteAccountWithGoogle(GoogleIdToken(idToken("someone-else@example.invalid"), "n"))
            }
            assertEquals(AuthFailure.GOOGLE_WRONG_ACCOUNT, wrong.failure)
            assertEquals(1, bodies.size)
            assertTrue(paths.none { it.endsWith("delete_my_account") })

            repository.deleteAccountWithGoogle(GoogleIdToken(idToken(email.uppercase()), "n2"))
            assertTrue(paths.any { it.endsWith("delete_my_account") })
            assertIs<AuthenticationState.SignedOut>(repository.state.value)
            assertNull(store.session)
        } finally { client.close() }
    }
}
