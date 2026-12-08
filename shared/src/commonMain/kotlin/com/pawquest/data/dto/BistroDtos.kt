package com.pawquest.data.dto

import com.pawquest.domain.model.BistroItem
import com.pawquest.domain.model.BistroReceipt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Wire shapes of the bistro_menu and bistro_feed RPCs; field names follow PostgreSQL. */

@Serializable
data class BistroItemDto(
    @SerialName("item_id") val itemId: String,
    @SerialName("asset_id") val assetId: String,
    val name: String,
    @SerialName("price_coins") val price: Int,
    val tier: String,
    @SerialName("meal_type") val type: String,
    @SerialName("menu_order") val order: Int,
    @SerialName("hunger_gain") val hunger: Int,
    @SerialName("happiness_gain") val happiness: Int,
    @SerialName("xp_gain") val xp: Int,
    val version: Int,
) {
    fun toDomain() = BistroItem(itemId, assetId, name, price, tier, type, order, hunger, happiness, xp, version)
}

@Serializable
internal data class BistroReceiptDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("request_id") val requestId: String,
    @SerialName("item_id") val itemId: String,
    @SerialName("wallet_transaction_id") val walletTransactionId: String,
    @SerialName("menu_version") val version: Int,
    @SerialName("item_name") val name: String,
    @SerialName("asset_id") val assetId: String,
    @SerialName("meal_type") val type: String,
    @SerialName("price_coins") val price: Int,
    @SerialName("coins_balance_after") val coinsAfter: Long,
    @SerialName("hunger_granted") val hunger: Int,
    @SerialName("happiness_granted") val happiness: Int,
    @SerialName("xp_granted") val xp: Int,
    @SerialName("pet_id") val petId: String,
    @SerialName("species_code") val species: String,
    @SerialName("created_at") val createdAt: String,
) {
    fun toDomain() = BistroReceipt(
        id, userId, requestId, itemId, walletTransactionId, version, name, assetId, type,
        price, coinsAfter, hunger, happiness, xp, petId, species, createdAt,
    )
}

internal fun BistroReceipt.toDto() = BistroReceiptDto(
    id, userId, requestId, itemId, walletTransactionId, version, name, assetId, type,
    price, coinsAfter, hunger, happiness, xp, petId, species, createdAt,
)
