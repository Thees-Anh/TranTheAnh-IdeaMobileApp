package com.pawquest.data.dto

import com.pawquest.domain.model.LuckyOperationKind
import com.pawquest.domain.model.PendingBistroMeal
import com.pawquest.domain.model.PendingItemCase
import com.pawquest.domain.model.PendingItemExchange
import com.pawquest.domain.model.PendingLuckyOperation
import com.pawquest.domain.model.WheelPayment
import com.pawquest.domain.repository.PendingPurchase
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Pins the on-device journal format. Journals written by earlier app versions must still be
 * readable after an update, so these strings may only change together with a migration.
 */
class PendingIntentFormatTest {
    private val user = "00000000-0000-4000-8000-000000000001"
    private val item = "00000000-0000-4000-8000-000000000002"
    private val request = "00000000-0000-4000-8000-000000000003"

    private fun <T> pinned(value: T, json: String, encode: (T) -> String, decode: (String) -> T) {
        assertEquals(json, encode(value), "journal text changed")
        assertEquals(value, decode(json), "existing journal no longer reads back")
    }

    @Test fun purchaseJournal() = pinned(
        PendingPurchase(user, item, 2, request),
        """{"userId":"$user","itemId":"$item","quantity":2,"requestId":"$request"}""",
        { it.toJournal() }, ::pendingPurchaseFromJournal,
    )

    @Test fun itemCaseJournal() = pinned(
        PendingItemCase(user, item, request),
        """{"userId":"$user","bannerId":"$item","requestId":"$request"}""",
        { it.toJournal() }, ::pendingItemCaseFromJournal,
    )

    @Test fun itemExchangeJournalOmitsDefaultConfirmation() {
        pinned(
            PendingItemExchange(user, item, request),
            """{"userId":"$user","itemId":"$item","requestId":"$request"}""",
            { it.toJournal() }, ::pendingItemExchangeFromJournal,
        )
        pinned(
            PendingItemExchange(user, item, request, confirmed = true),
            """{"userId":"$user","itemId":"$item","requestId":"$request","confirmed":true}""",
            { it.toJournal() }, ::pendingItemExchangeFromJournal,
        )
    }

    @Test fun bistroJournal() = pinned(
        PendingBistroMeal(user, item, request, 50),
        """{"userId":"$user","itemId":"$item","requestId":"$request","expectedPrice":50}""",
        { it.toJournal() }, ::pendingBistroMealFromJournal,
    )

    @Test fun luckyOperationJournalForSpinAndRedemption() {
        pinned(
            PendingLuckyOperation(user, request, LuckyOperationKind.SPIN, bannerId = item, payment = WheelPayment.COINS, confirmed = true),
            """{"userId":"$user","requestId":"$request","kind":"SPIN","bannerId":"$item","payment":"COINS","confirmed":true}""",
            { it.toJournal() }, ::pendingLuckyOperationFromJournal,
        )
        pinned(
            PendingLuckyOperation(user, request, LuckyOperationKind.PET_REDEMPTION, speciesCode = "puppy"),
            """{"userId":"$user","requestId":"$request","kind":"PET_REDEMPTION","speciesCode":"puppy"}""",
            { it.toJournal() }, ::pendingLuckyOperationFromJournal,
        )
    }
}
