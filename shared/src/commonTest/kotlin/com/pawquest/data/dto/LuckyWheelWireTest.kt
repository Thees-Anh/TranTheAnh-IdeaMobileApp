package com.pawquest.data.dto

import com.pawquest.domain.model.LuckyWheelReceipt
import com.pawquest.domain.model.LuckyWheelSpinRequest
import com.pawquest.domain.model.PetShardRequest
import com.pawquest.domain.model.WheelPayment
import com.pawquest.domain.model.WheelReward
import com.pawquest.domain.model.WheelSector
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the app sends to and reads from the Lucky Wheel RPCs. */
class LuckyWheelWireTest {
    private val id = "e2800000-0000-0000-0000-000000000001"
    private val stamp = "2026-11-10T10:00:00Z"

    @Test fun spinRequestCarriesOnlyBannerPaymentAndRequestId() {
        val json = Json.encodeToString(LuckyWheelSpinRequestDto.serializer(), LuckyWheelSpinRequest(id, WheelPayment.TICKET, id).toDto())
        assertEquals("""{"p_banner_id":"$id","p_payment_method":"TICKET","p_request_id":"$id"}""", json)
        assertFalse(json.contains("reward")); assertFalse(json.contains("price")); assertFalse(json.contains("user"))
    }

    @Test fun petRedemptionSendsSpeciesNotPrice() {
        val json = Json.encodeToString(PetShardRequestDto.serializer(), PetShardRequest("puppy", id).toDto())
        assertTrue(json.contains("p_species_code")); assertFalse(json.contains("price"))
    }

    @Test fun receiptKeepsBothOutcomeAndOriginalSector() {
        val json = Json { ignoreUnknownKeys = true }
        val receipt = LuckyWheelReceipt(id, id, id, id, 1, WheelSector.PET_UNLOCK, WheelPayment.COINS,
            100, 0, WheelReward.PET_UNLOCK_CONVERTED_TO_SHARDS, null, 0, null, 50, 0, 0, 900, 100, 0, stamp)
        val text = json.encodeToString(LuckyWheelReceiptDto.serializer(), receipt.toDto())
        assertTrue(text.contains("\"original_sector_id\":\"PET_UNLOCK\""))
        assertTrue(text.contains("\"actual_reward_type\":\"PET_UNLOCK_CONVERTED_TO_SHARDS\""))
        assertEquals(receipt, json.decodeFromString(LuckyWheelReceiptDto.serializer(), text).toDomain())
    }
}
