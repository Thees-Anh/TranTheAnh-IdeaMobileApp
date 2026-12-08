package com.pawquest.domain.repository

import com.pawquest.domain.model.PendingPurchase

interface PendingPurchaseStore {
    suspend fun load(owner: String): PendingPurchase?
    /** Returns the already stored purchase if one exists; never replaces it. */
    suspend fun save(purchase: PendingPurchase): PendingPurchase
    suspend fun clear(purchase: PendingPurchase)
}
