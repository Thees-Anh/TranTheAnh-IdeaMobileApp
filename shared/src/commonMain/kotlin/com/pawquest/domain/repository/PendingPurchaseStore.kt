package com.pawquest.domain.repository

import com.pawquest.domain.model.PendingPurchase
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface PendingPurchaseStore {
    suspend fun load(owner: String): PendingPurchase?
    /** Returns the already stored purchase if one exists; never replaces it. */
    suspend fun save(purchase: PendingPurchase): PendingPurchase
    suspend fun clear(purchase: PendingPurchase)
}

/** Process-lifetime store for platforms/tests without durable storage. */
class InMemoryPendingPurchaseStore: PendingPurchaseStore {
    private val lock=Mutex()
    private val rows=mutableMapOf<String,PendingPurchase>()
    override suspend fun load(owner: String)=lock.withLock {rows[owner]}
    override suspend fun save(purchase: PendingPurchase)=lock.withLock {rows.getOrPut(purchase.userId) {purchase}}
    override suspend fun clear(purchase: PendingPurchase)=lock.withLock {if(rows[purchase.userId]==purchase) rows.remove(purchase.userId);Unit}
}
