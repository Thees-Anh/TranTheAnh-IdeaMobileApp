package com.pawquest.data.dto

import com.pawquest.domain.model.LuckyWheelBalances
import com.pawquest.domain.model.LuckyWheelConfiguration
import com.pawquest.domain.model.LuckyWheelReceipt
import com.pawquest.domain.model.LuckyWheelSpinRequest
import com.pawquest.domain.model.PetShardCatalogEntry
import com.pawquest.domain.model.PetShardQuote
import com.pawquest.domain.model.PetShardReceipt
import com.pawquest.domain.model.PetShardRequest
import com.pawquest.domain.model.WheelPayment
import com.pawquest.domain.model.WheelReward
import com.pawquest.domain.model.WheelSector
import com.pawquest.domain.model.WheelSectorConfiguration
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Wire shapes of the Lucky Wheel and Pet Exchange RPCs. Field names follow the PostgreSQL
 * functions; the domain models keep their own names and validation. Enums travel by name.
 */

@Serializable
internal data class WheelSectorConfigurationDto(
    @SerialName("sector_id") val sector: WheelSector,
    val position: Int,
    val weight: Int,
    val amount: Int,
    @SerialName("food_item_id") val foodItemId: String? = null,
) {
    fun toDomain() = WheelSectorConfiguration(sector, position, weight, amount, foodItemId)
}

@Serializable
internal data class LuckyWheelConfigurationDto(
    @SerialName("banner_id") val bannerId: String,
    val enabled: Boolean,
    @SerialName("version_id") val versionId: String,
    val version: Int,
    @SerialName("price_coins") val priceCoins: Int,
    @SerialName("ticket_cost") val ticketCost: Int,
    @SerialName("fallback_pet_shards") val fallbackPetShards: Int,
    val sectors: List<WheelSectorConfigurationDto>,
) {
    fun toDomain() = LuckyWheelConfiguration(
        bannerId, enabled, versionId, version, priceCoins, ticketCost, fallbackPetShards,
        sectors.map { it.toDomain() },
    )
}

@Serializable
internal data class LuckyWheelBalancesDto(val coins: Long, val tickets: Long, @SerialName("pet_shards") val petShards: Long) {
    fun toDomain() = LuckyWheelBalances(coins, tickets, petShards)
}

/** Exactly the three accepted spin inputs; there is no client reward/price/seed/user field. */
@Serializable
internal data class LuckyWheelSpinRequestDto(
    @SerialName("p_banner_id") val bannerId: String,
    @SerialName("p_payment_method") val payment: WheelPayment,
    @SerialName("p_request_id") val requestId: String,
)

internal fun LuckyWheelSpinRequest.toDto() = LuckyWheelSpinRequestDto(bannerId, payment, requestId)

@Serializable
internal data class PetShardRequestDto(
    @SerialName("p_species_code") val speciesCode: String,
    @SerialName("p_request_id") val requestId: String,
)

internal fun PetShardRequest.toDto() = PetShardRequestDto(speciesCode, requestId)

@Serializable
internal data class LuckyWheelReceiptDto(
    @SerialName("transaction_id") val transactionId: String,
    @SerialName("request_id") val requestId: String,
    @SerialName("banner_id") val bannerId: String,
    @SerialName("version_id") val versionId: String,
    @SerialName("configuration_version") val configurationVersion: Int,
    @SerialName("original_sector_id") val originalSector: WheelSector,
    @SerialName("payment_method") val payment: WheelPayment,
    @SerialName("coins_spent") val coinsSpent: Int,
    @SerialName("tickets_spent") val ticketsSpent: Int,
    @SerialName("actual_reward_type") val actualReward: WheelReward,
    @SerialName("food_item_id") val foodItemId: String? = null,
    @SerialName("food_quantity") val foodQuantity: Int,
    @SerialName("selected_pet_id") val selectedPetId: String? = null,
    @SerialName("pet_shards_earned") val petShardsEarned: Int,
    @SerialName("tickets_earned") val ticketsEarned: Int,
    @SerialName("coins_earned") val coinsEarned: Int,
    @SerialName("coins_balance_after") val coinsBalanceAfter: Long,
    @SerialName("pet_shards_balance_after") val petShardsBalanceAfter: Long,
    @SerialName("tickets_balance_after") val ticketsBalanceAfter: Long,
    @SerialName("created_at") val createdAt: String,
) {
    fun toDomain() = LuckyWheelReceipt(
        transactionId, requestId, bannerId, versionId, configurationVersion, originalSector, payment,
        coinsSpent, ticketsSpent, actualReward, foodItemId, foodQuantity, selectedPetId, petShardsEarned,
        ticketsEarned, coinsEarned, coinsBalanceAfter, petShardsBalanceAfter, ticketsBalanceAfter, createdAt,
    )
}

internal fun LuckyWheelReceipt.toDto() = LuckyWheelReceiptDto(
    transactionId, requestId, bannerId, versionId, configurationVersion, originalSector, payment,
    coinsSpent, ticketsSpent, actualReward, foodItemId, foodQuantity, selectedPetId, petShardsEarned,
    ticketsEarned, coinsEarned, coinsBalanceAfter, petShardsBalanceAfter, ticketsBalanceAfter, createdAt,
)

@Serializable
internal data class PetShardQuoteDto(
    @SerialName("request_id") val requestId: String,
    @SerialName("version_id") val versionId: String,
    @SerialName("species_code") val speciesCode: String,
    val price: Int,
    @SerialName("expires_at") val expiresAt: String,
) {
    fun toDomain() = PetShardQuote(requestId, versionId, speciesCode, price, expiresAt)
}

@Serializable
internal data class PetShardReceiptDto(
    @SerialName("transaction_id") val transactionId: String,
    @SerialName("request_id") val requestId: String,
    @SerialName("version_id") val versionId: String,
    @SerialName("species_code") val speciesCode: String,
    @SerialName("shards_spent") val shardsSpent: Int,
    @SerialName("pet_shards_balance_after") val petShardsBalanceAfter: Long,
    @SerialName("created_at") val createdAt: String,
) {
    fun toDomain() = PetShardReceipt(transactionId, requestId, versionId, speciesCode, shardsSpent, petShardsBalanceAfter, createdAt)
}

@Serializable
internal data class PetShardCatalogEntryDto(
    @SerialName("version_id") val versionId: String,
    @SerialName("species_code") val speciesCode: String,
    val price: Int,
    val name: String,
    @SerialName("renderer_key") val rendererKey: String,
    val owned: Boolean,
) {
    fun toDomain() = PetShardCatalogEntry(versionId, speciesCode, price, name, rendererKey, owned)
}
