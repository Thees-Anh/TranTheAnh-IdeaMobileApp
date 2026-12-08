package com.pawquest.data.repository

import com.pawquest.domain.model.PendingBistroMeal
import com.pawquest.domain.model.PendingItemCase
import com.pawquest.domain.model.PendingItemExchange
import com.pawquest.domain.model.PendingLuckyOperation
import com.pawquest.domain.model.PendingPurchase
import com.pawquest.domain.repository.AppStatusRepository
import com.pawquest.domain.repository.BistroIntentStore
import com.pawquest.domain.repository.PendingItemCaseStore
import com.pawquest.domain.repository.PendingItemExchangeStore
import com.pawquest.domain.repository.PendingLuckyOperationStore
import com.pawquest.domain.repository.PendingPurchaseStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/*
 * Stand-ins used when a platform has no durable storage or the backend is not configured.
 * Paid flows fail closed with them; nothing here talks to a server.
 */

class UnconfiguredAppStatusRepository: AppStatusRepository {
    override suspend fun updateRequired(versionCode: Int)=false
}

class UnavailableBistroIntentStore: BistroIntentStore {
    override suspend fun load(owner: String): PendingBistroMeal?=null
    override suspend fun save(request: PendingBistroMeal): PendingBistroMeal=error("Secure meal storage unavailable")
    override suspend fun clear(request: PendingBistroMeal)=Unit
}

class UnavailableItemExchangeStore: PendingItemExchangeStore {
    override suspend fun load(userId: String): PendingItemExchange?=error("Exchange storage unavailable")
    override suspend fun save(request: PendingItemExchange): PendingItemExchange=error("Exchange storage unavailable")
    override suspend fun clear(request: PendingItemExchange): Unit=error("Exchange storage unavailable")
}

class UnavailablePendingItemCaseStore : PendingItemCaseStore {
    override suspend fun load(userId: String): PendingItemCase? = error("Durable Item Case storage is unavailable.")
    override suspend fun saveIfAbsent(request: PendingItemCase): PendingItemCase = error("Durable Item Case storage is unavailable.")
    override suspend fun clear(request: PendingItemCase): Unit = error("Durable Item Case storage is unavailable.")
}

class UnavailableLuckyOperationStore : PendingLuckyOperationStore {
    override suspend fun load(owner: String): PendingLuckyOperation?=error("Secure storage unavailable")
    override suspend fun save(request: PendingLuckyOperation): PendingLuckyOperation=error("Secure storage unavailable")
    override suspend fun clear(request: PendingLuckyOperation): Unit=error("Secure storage unavailable")
}

/** Process-lifetime store for platforms/tests without durable storage. */
class InMemoryPendingPurchaseStore: PendingPurchaseStore {
    private val lock=Mutex()
    private val rows=mutableMapOf<String,PendingPurchase>()
    override suspend fun load(owner: String)=lock.withLock {rows[owner]}
    override suspend fun save(purchase: PendingPurchase)=lock.withLock {rows.getOrPut(purchase.userId) {purchase}}
    override suspend fun clear(purchase: PendingPurchase)=lock.withLock {if(rows[purchase.userId]==purchase) rows.remove(purchase.userId);Unit}
}
