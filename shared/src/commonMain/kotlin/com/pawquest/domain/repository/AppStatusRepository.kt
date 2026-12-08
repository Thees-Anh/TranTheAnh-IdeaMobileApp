package com.pawquest.domain.repository

/** Server-side minimum app version (public.app_status). Works before sign-in. */
interface AppStatusRepository {
    suspend fun updateRequired(versionCode: Int): Boolean
}
