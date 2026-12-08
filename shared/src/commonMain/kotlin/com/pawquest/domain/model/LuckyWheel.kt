package com.pawquest.domain.model

import kotlin.time.Instant

enum class WheelPayment { COINS, TICKET }
enum class WheelSector {
    FOOD, COINS_50, PET_SHARDS_5, PET_SHARDS_10, LUCKY_TICKET_1, PET_SHARDS_20, PET_SHARDS_50, PET_UNLOCK
}
enum class WheelReward { FOOD, COINS, PET_SHARDS, TICKET, PET_UNLOCKED, PET_UNLOCK_CONVERTED_TO_SHARDS }

/** Display data only. All draw, payment, ownership and reward decisions belong to PostgreSQL. */
data class WheelSectorConfiguration(
    val sector: WheelSector,
    val position: Int,
    val weight: Int,
    val amount: Int,
    val foodItemId: String? = null,
) {
    init {
        require(position == sector.ordinal && weight in 1..10_000 && amount in 1..1_000_000)
        require((sector == WheelSector.FOOD) == (foodItemId != null))
        foodItemId?.let(::requireCaseUuid)
    }
}
data class LuckyWheelConfiguration(
    val bannerId: String,
    val enabled: Boolean,
    val versionId: String,
    val version: Int,
    val priceCoins: Int,
    val ticketCost: Int,
    val fallbackPetShards: Int,
    val sectors: List<WheelSectorConfiguration>,
) {
    init {
        requireCaseUuid(bannerId); requireCaseUuid(versionId)
        require(version > 0 && priceCoins in 1..1_000_000 && ticketCost == 1 && fallbackPetShards in 1..1_000_000)
        require(sectors.size == 8 && sectors.map { it.sector }.toSet().size == 8 && sectors.sumOf { it.weight } == 10_000)
    }
}
data class LuckyWheelBalances(val coins: Long, val tickets: Long, val petShards: Long) {
    init { require(coins >= 0 && tickets >= 0 && petShards >= 0) }
}
/** Exactly the three accepted spin inputs; there is no client reward/price/seed/user field. */
data class LuckyWheelSpinRequest(
    val bannerId: String,
    val payment: WheelPayment,
    val requestId: String,
) {
    init { requireCaseUuid(bannerId); requireCaseUuid(requestId) }
}
data class PetShardRequest(
    val speciesCode: String,
    val requestId: String,
) {
    init { require(speciesCode in redeemablePetCodes); requireCaseUuid(requestId) }
}
val redeemablePetCodes: Set<String> = setOf("rabbit", "puppy", "capybara")

/** Original sector is independent of actual reward; never substitute shards for PET_UNLOCK in the animation. */
data class LuckyWheelReceipt(
    val transactionId: String,
    val requestId: String,
    val bannerId: String,
    val versionId: String,
    val configurationVersion: Int,
    val originalSector: WheelSector,
    val payment: WheelPayment,
    val coinsSpent: Int,
    val ticketsSpent: Int,
    val actualReward: WheelReward,
    val foodItemId: String? = null,
    val foodQuantity: Int,
    val selectedPetId: String? = null,
    val petShardsEarned: Int,
    val ticketsEarned: Int,
    val coinsEarned: Int,
    val coinsBalanceAfter: Long,
    val petShardsBalanceAfter: Long,
    val ticketsBalanceAfter: Long,
    val createdAt: String,
) {
    init {
        listOf(transactionId, requestId, bannerId, versionId).forEach(::requireCaseUuid)
        require(configurationVersion > 0)
        require(coinsSpent >= 0 && ticketsSpent in 0..1 && foodQuantity >= 0 && petShardsEarned >= 0 && ticketsEarned >= 0 && coinsEarned >= 0)
        require(coinsBalanceAfter >= 0 && petShardsBalanceAfter >= 0 && ticketsBalanceAfter >= 0)
        require(if (payment == WheelPayment.COINS) coinsSpent > 0 && ticketsSpent == 0 else coinsSpent == 0 && ticketsSpent == 1)
        require((actualReward == WheelReward.FOOD) == (foodItemId != null && foodQuantity > 0))
        require((actualReward == WheelReward.PET_UNLOCKED) == (selectedPetId != null))
        require(selectedPetId == null || selectedPetId in redeemablePetCodes)
        require((coinsEarned > 0) == (actualReward == WheelReward.COINS))
        require((ticketsEarned > 0) == (actualReward == WheelReward.TICKET))
        require((petShardsEarned > 0) == (actualReward in setOf(WheelReward.PET_SHARDS, WheelReward.PET_UNLOCK_CONVERTED_TO_SHARDS)))
        require(when (originalSector) {
            WheelSector.FOOD -> actualReward == WheelReward.FOOD
            WheelSector.COINS_50 -> actualReward == WheelReward.COINS
            WheelSector.LUCKY_TICKET_1 -> actualReward == WheelReward.TICKET
            WheelSector.PET_UNLOCK -> actualReward in setOf(WheelReward.PET_UNLOCKED, WheelReward.PET_UNLOCK_CONVERTED_TO_SHARDS)
            else -> actualReward == WheelReward.PET_SHARDS
        })
        foodItemId?.let(::requireCaseUuid)
        Instant.parse(createdAt)
    }
}
data class PetShardQuote(
    val requestId: String,
    val versionId: String,
    val speciesCode: String,
    val price: Int,
    val expiresAt: String,
) {
    init {
        requireCaseUuid(requestId); requireCaseUuid(versionId)
        require(speciesCode in redeemablePetCodes && price in 1..1_000_000); Instant.parse(expiresAt)
    }
}
data class PetShardReceipt(
    val transactionId: String,
    val requestId: String,
    val versionId: String,
    val speciesCode: String,
    val shardsSpent: Int,
    val petShardsBalanceAfter: Long,
    val createdAt: String,
) {
    init {
        listOf(transactionId, requestId, versionId).forEach(::requireCaseUuid)
        require(speciesCode in redeemablePetCodes && shardsSpent in 1..1_000_000 && petShardsBalanceAfter >= 0)
        Instant.parse(createdAt)
    }
}
data class PetShardCatalogEntry(
    val versionId: String,
    val speciesCode: String,
    val price: Int, val name: String,
    val rendererKey: String,
    val owned: Boolean,
)

enum class LuckyWheelRejection {
    INVALID_REQUEST, ACCOUNT_UNAVAILABLE, REQUEST_CONFLICT, RATE_LIMITED, BUSY, BANNER_UNAVAILABLE,
    CONFIGURATION_UNAVAILABLE, INSUFFICIENT_COINS, INSUFFICIENT_TICKETS, INVENTORY_FULL,
    PET_UNAVAILABLE, ALREADY_OWNED, INSUFFICIENT_SHARDS, QUOTE_REQUIRED, QUOTE_EXPIRED, PRICE_CHANGED,
    /** Hunger or Water ≤ 25: nothing charged or drawn; care for the pet first. */
    PET_NEEDS_CARE
}
sealed interface LuckyWheelResponse {
    data class Spun(val receipt: LuckyWheelReceipt) : LuckyWheelResponse
    data class Rejected(val reason: LuckyWheelRejection) : LuckyWheelResponse
}
sealed interface PetShardResponse {
    data class Quoted(val quote: PetShardQuote) : PetShardResponse
    data class Redeemed(val receipt: PetShardReceipt) : PetShardResponse
    data class Rejected(val reason: LuckyWheelRejection) : PetShardResponse
}
