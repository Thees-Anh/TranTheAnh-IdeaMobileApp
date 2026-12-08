package com.pawquest.data.dto

import com.pawquest.domain.model.LuckyOperationKind
import com.pawquest.domain.model.PendingBistroMeal
import com.pawquest.domain.model.PendingItemCase
import com.pawquest.domain.model.PendingItemExchange
import com.pawquest.domain.model.PendingLuckyOperation
import com.pawquest.domain.model.WheelPayment
import com.pawquest.domain.repository.PendingPurchase
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/*
 * On-device journal format for requests whose server outcome is not yet known. These files may
 * already exist on users' phones, so property names and defaults must not change: a renamed field
 * would make a pending request unreadable after an update. PendingIntentFormatTest pins them.
 */

internal val journalJson = Json

@Serializable
internal data class PendingPurchaseDto(val userId: String, val itemId: String, val quantity: Int, val requestId: String) {
    fun toDomain() = PendingPurchase(userId, itemId, quantity, requestId)
}

@Serializable
internal data class PendingItemCaseDto(val userId: String, val bannerId: String, val requestId: String) {
    fun toDomain() = PendingItemCase(userId, bannerId, requestId)
}

@Serializable
internal data class PendingItemExchangeDto(val userId: String, val itemId: String, val requestId: String, val confirmed: Boolean = false) {
    fun toDomain() = PendingItemExchange(userId, itemId, requestId, confirmed)
}

@Serializable
internal data class PendingBistroMealDto(val userId: String, val itemId: String, val requestId: String, val expectedPrice: Int) {
    fun toDomain() = PendingBistroMeal(userId, itemId, requestId, expectedPrice)
}

@Serializable
internal data class PendingLuckyOperationDto(
    val userId: String,
    val requestId: String,
    val kind: LuckyOperationKind,
    val bannerId: String? = null,
    val payment: WheelPayment? = null,
    val speciesCode: String? = null,
    val confirmed: Boolean = false,
) {
    fun toDomain() = PendingLuckyOperation(userId, requestId, kind, bannerId, payment, speciesCode, confirmed)
}

fun PendingPurchase.toJournal(): String =
    journalJson.encodeToString(PendingPurchaseDto.serializer(), PendingPurchaseDto(userId, itemId, quantity, requestId))
fun pendingPurchaseFromJournal(text: String): PendingPurchase =
    journalJson.decodeFromString(PendingPurchaseDto.serializer(), text).toDomain()

fun PendingItemCase.toJournal(): String =
    journalJson.encodeToString(PendingItemCaseDto.serializer(), PendingItemCaseDto(userId, bannerId, requestId))
fun pendingItemCaseFromJournal(text: String): PendingItemCase =
    journalJson.decodeFromString(PendingItemCaseDto.serializer(), text).toDomain()

fun PendingItemExchange.toJournal(): String =
    journalJson.encodeToString(PendingItemExchangeDto.serializer(), PendingItemExchangeDto(userId, itemId, requestId, confirmed))
fun pendingItemExchangeFromJournal(text: String): PendingItemExchange =
    journalJson.decodeFromString(PendingItemExchangeDto.serializer(), text).toDomain()

fun PendingBistroMeal.toJournal(): String =
    journalJson.encodeToString(PendingBistroMealDto.serializer(), PendingBistroMealDto(userId, itemId, requestId, expectedPrice))
fun pendingBistroMealFromJournal(text: String): PendingBistroMeal =
    journalJson.decodeFromString(PendingBistroMealDto.serializer(), text).toDomain()

fun PendingLuckyOperation.toJournal(): String = journalJson.encodeToString(
    PendingLuckyOperationDto.serializer(),
    PendingLuckyOperationDto(userId, requestId, kind, bannerId, payment, speciesCode, confirmed),
)
fun pendingLuckyOperationFromJournal(text: String): PendingLuckyOperation =
    journalJson.decodeFromString(PendingLuckyOperationDto.serializer(), text).toDomain()
