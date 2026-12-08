package com.pawquest.domain.usecase

import com.pawquest.domain.model.PendingItemCase
import com.pawquest.domain.model.PendingItemExchange
import com.pawquest.domain.model.PendingLuckyOperation
import com.pawquest.domain.repository.InventoryRepository
import com.pawquest.domain.repository.ItemCaseRepository
import com.pawquest.domain.repository.LuckyWheelRepository
import com.pawquest.domain.repository.PendingItemCaseStore
import com.pawquest.domain.repository.PendingItemExchangeStore
import com.pawquest.domain.repository.PendingLuckyOperationStore
import com.pawquest.domain.repository.PetRepository
import com.pawquest.domain.repository.PetShardExchangeRepository
import com.pawquest.domain.repository.ShardRepository

/*
 * Mystery case, item exchange and Lucky Wheel. Only backend-confirmed results grant rewards;
 * the client never calculates a draw, price or reward. Every chargeable request is journaled
 * first and keeps its key until the server has answered.
 */

class ManageItemCase(
    private val cases: ItemCaseRepository,
    private val shards: ShardRepository,
    private val pets: PetRepository,
    private val inventory: InventoryRepository,
    private val journal: PendingItemCaseStore,
) {
    private val openItemCase = OpenItemCase(cases)
    suspend fun configuration(bannerId: String) = cases.getConfiguration(bannerId)
    suspend fun history() = cases.getHistory()
    suspend fun balances() = shards.getBalances()
    suspend fun itemLedger() = shards.getItemLedger()
    /** Coins come from the pet snapshot's wallet. */
    suspend fun petSnapshot() = pets.restore()
    suspend fun inventory() = inventory.getInventory()
    suspend fun pending(owner: String) = journal.load(owner)
    /** Keeps an existing intent instead of replacing its key. */
    suspend fun remember(request: PendingItemCase) = journal.saveIfAbsent(request)
    suspend fun open(request: PendingItemCase) = openItemCase(request)
    suspend fun forget(request: PendingItemCase) = journal.clear(request)
}

class ManageItemExchange(
    private val shards: ShardRepository,
    private val inventory: InventoryRepository,
    private val journal: PendingItemExchangeStore,
) {
    suspend fun balances() = shards.getBalances()
    suspend fun inventory() = inventory.getInventory()
    suspend fun pending(owner: String) = journal.load(owner)
    /** The same intent may only upgrade to confirmed; another key is preserved. */
    suspend fun remember(request: PendingItemExchange) = journal.save(request)
    /** An unconfirmed request asks for a quote; a confirmed one redeems it. */
    suspend fun send(request: PendingItemExchange) =
        if (request.confirmed) shards.redeemItem(request) else shards.quoteItem(request)
    suspend fun forget(request: PendingItemExchange) = journal.clear(request)
}

class ManageLuckyWheel(
    private val wheel: LuckyWheelRepository,
    private val exchange: PetShardExchangeRepository,
    private val journal: PendingLuckyOperationStore,
    private val inventory: InventoryRepository,
    private val pets: PetRepository,
) {
    suspend fun configuration(bannerId: String) = wheel.configuration(bannerId)
    suspend fun balances() = wheel.balances()
    suspend fun petCatalog() = exchange.catalog()
    suspend fun inventory() = inventory.getInventory()
    suspend fun petCollection() = pets.collection()
    suspend fun history(beforeCreatedAt: String?, beforeTransactionId: String?, limit: Int) =
        wheel.history(beforeCreatedAt, beforeTransactionId, limit)
    suspend fun pending(owner: String) = journal.load(owner)
    suspend fun remember(request: PendingLuckyOperation) = journal.save(request)
    suspend fun spin(request: PendingLuckyOperation) = wheel.spin(request.spinRequest(), request.userId)
    /** An unconfirmed pet request asks for a quote; a confirmed one redeems it. */
    suspend fun exchangePet(request: PendingLuckyOperation) =
        if (request.confirmed) exchange.redeem(request.petRequest(), request.userId)
        else exchange.quote(request.petRequest(), request.userId)
    suspend fun forget(request: PendingLuckyOperation) = journal.clear(request)
}
