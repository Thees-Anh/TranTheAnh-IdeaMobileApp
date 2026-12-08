package com.pawquest.domain.model

/** When to offer an update: newer than this build, and not postponed for that same version within a day. */
object UpdatePromptPolicy {
    const val POSTPONE_MILLIS = 24L * 60 * 60 * 1000
    fun shouldOffer(available: Int?, installed: Int, postponedVersion: Int?, postponedAtMillis: Long, nowMillis: Long): Boolean {
        if (available == null || installed <= 0 || available <= installed) return false
        val recentlyPostponed = postponedVersion == available && nowMillis - postponedAtMillis in 0 until POSTPONE_MILLIS
        return !recentlyPostponed
    }
}
