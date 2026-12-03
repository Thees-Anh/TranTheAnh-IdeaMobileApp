package com.pawquest

import android.content.Context
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability
import com.pawquest.domain.repository.AvailableUpdateSource
import com.pawquest.domain.repository.UpdatePromptPolicy
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Asks Google Play (In-App Updates API) whether a newer build is available for this install.
 * Only installs from Play get an answer; sideloaded/debug builds simply see no update.
 * "Later" is remembered per version so the notice returns after a day, or at once for a newer one.
 */
class PlayAvailableUpdateSource(
    context: Context,
    private val installedVersionCode: Int,
    private val debugOfferedVersion: Int? = null,
) : AvailableUpdateSource {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("pawquest_update_prompt", Context.MODE_PRIVATE)

    override suspend fun availableVersionCode(): Int? {
        val available = debugOfferedVersion ?: storeVersion() ?: return null
        val offer = UpdatePromptPolicy.shouldOffer(available, installedVersionCode,
            prefs.getInt(POSTPONED_VERSION, -1).takeIf { it > 0 }, prefs.getLong(POSTPONED_AT, 0), System.currentTimeMillis())
        return available.takeIf { offer }
    }

    override fun postpone(versionCode: Int) {
        prefs.edit().putInt(POSTPONED_VERSION, versionCode).putLong(POSTPONED_AT, System.currentTimeMillis()).apply()
    }

    private suspend fun storeVersion(): Int? = try {
        withTimeoutOrNull(5_000) {
            val info = suspendCancellableCoroutine<AppUpdateInfo?> { continuation ->
                AppUpdateManagerFactory.create(appContext).appUpdateInfo
                    .addOnSuccessListener { continuation.resume(it) }
                    .addOnFailureListener { continuation.resume(null) }
            }
            info?.takeIf { it.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE }?.availableVersionCode()
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val POSTPONED_VERSION = "postponed_version"
        const val POSTPONED_AT = "postponed_at"
    }
}
