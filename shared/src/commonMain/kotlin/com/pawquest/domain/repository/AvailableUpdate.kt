package com.pawquest.domain.repository

/**
 * Optional store update (never forced; forced updates use [com.pawquest.domain.usecase.AppUpdateCheck]).
 * Implementations never throw: unknown or failing checks mean "no update".
 */
interface AvailableUpdateSource {
    /** Version code the store offers to this install, or null when up to date or unknown. */
    suspend fun availableVersionCode(): Int?
    /** The person chose "Later" for [versionCode]. */
    fun postpone(versionCode: Int)
}
