package com.pawquest.domain.repository

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdatePromptPolicyTest {
    private val day = UpdatePromptPolicy.POSTPONE_MILLIS

    @Test fun offersOnlyNewerVersions() {
        assertTrue(UpdatePromptPolicy.shouldOffer(10002, 10001, null, 0, 1_000))
        assertFalse(UpdatePromptPolicy.shouldOffer(10001, 10001, null, 0, 1_000))
        assertFalse(UpdatePromptPolicy.shouldOffer(null, 10001, null, 0, 1_000))
        assertFalse(UpdatePromptPolicy.shouldOffer(10002, 0, null, 0, 1_000))
    }

    @Test fun laterHidesThatVersionForADayButNotANewerOne() {
        val postponedAt = 5 * day
        assertFalse(UpdatePromptPolicy.shouldOffer(10002, 10001, 10002, postponedAt, postponedAt + day - 1))
        assertTrue(UpdatePromptPolicy.shouldOffer(10002, 10001, 10002, postponedAt, postponedAt + day))
        assertTrue(UpdatePromptPolicy.shouldOffer(10003, 10001, 10002, postponedAt, postponedAt + 1))
        // A clock set backwards never hides the update forever.
        assertTrue(UpdatePromptPolicy.shouldOffer(10002, 10001, 10002, postponedAt, postponedAt - 1))
    }
}
