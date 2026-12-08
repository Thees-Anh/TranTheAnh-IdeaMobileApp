package com.pawquest.domain.usecase

import com.pawquest.domain.model.AuthenticationState
import com.pawquest.domain.repository.AuthenticationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The signed-in account that owns pending requests and server reads; null when signed out. */
class CurrentUser(private val authentication: AuthenticationRepository) {
    /** Emits on sign-in, sign-out and account switch only. */
    val ids: Flow<String?> = authentication.state
        .map { (it as? AuthenticationState.SignedIn)?.account?.userId }
        .distinctUntilChanged()

    fun id(): String? = (authentication.state.value as? AuthenticationState.SignedIn)?.account?.userId
}
