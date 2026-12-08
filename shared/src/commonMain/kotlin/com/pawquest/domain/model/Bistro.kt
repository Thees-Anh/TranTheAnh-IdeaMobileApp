package com.pawquest.domain.model

data class BistroItem(val itemId: String,val assetId: String,
    val name: String,val price: Int,val tier: String,val type: String,
    val order: Int,val hunger: Int,
    val happiness: Int,val xp: Int,val version: Int) {
    init {requireCaseUuid(itemId);require(assetId in BistroAssets.ids && price>0 && tier in setOf("BASIC","TASTY","PREMIUM","ROYAL") && type in setOf("food","drink") && order in 1..12 && hunger in 0..100 && happiness in 0..100 && xp in 0..1000 && version>0)}
}
object BistroAssets {val ids=setOf("food-bone-biscuit","food-fresh-carrot","food-warm-milk","food-taiyaki","food-onigiri","food-boba-tea","food-cat-pudding","food-ramen-bowl","food-salmon-sushi","food-berry-parfait","food-wagyu-steak","food-royal-hotpot")}
data class PendingBistroMeal(val userId: String,val itemId: String,val requestId: String,val expectedPrice: Int) {
    init {requireCaseUuid(userId);requireCaseUuid(itemId);requireCaseUuid(requestId);require(expectedPrice>0)}
}
data class BistroReceipt(val id: String,val userId: String,
    val requestId: String,val itemId: String,
    val walletTransactionId: String,val version: Int,
    val name: String,val assetId: String,val type: String,
    val price: Int,val coinsAfter: Long,
    val hunger: Int,val happiness: Int,
    val xp: Int,val petId: String,
    val species: String,val createdAt: String) {
    init {listOf(id,userId,requestId,itemId,walletTransactionId,petId).forEach(::requireCaseUuid)
        require(assetId in BistroAssets.ids && type in setOf("food","drink") && price>0 && coinsAfter>=0 && hunger in 0..100 && happiness in 0..100 && xp in 0..1000 && version>0)}
}
sealed interface BistroResponse {
    data class Fed(val receipt: BistroReceipt): BistroResponse
    data class Rejected(val reason: String): BistroResponse
}
