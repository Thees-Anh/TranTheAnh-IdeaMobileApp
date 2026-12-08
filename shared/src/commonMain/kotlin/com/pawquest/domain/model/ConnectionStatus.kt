package com.pawquest.domain.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Connectivity as observed by server calls. Repositories report it; the UI observes
 * [offlineDataFrom] to show the offline banner and to refresh once the connection returns.
 *
 * One instance is shared through DI by every repository and the UI of an app container.
 * Repositories built on their own (tests, previews) get a private instance, so state never
 * leaks between them.
 */
class ConnectionStatus {
    private val state = MutableStateFlow<Instant?>(null)

    /** When non-null, the UI shows cached data last confirmed at this instant. */
    val offlineDataFrom: StateFlow<Instant?> = state.asStateFlow()

    /** Keeps the first offline instant until [online] is called. */
    fun usingCache(savedAt: Instant?) { state.update { it ?: savedAt ?: Clock.System.now() } }

    fun online() { state.value = null }
}
