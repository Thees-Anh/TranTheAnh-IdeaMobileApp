package com.pawquest.domain.repository

import com.pawquest.domain.model.PendingBistroMeal

interface BistroIntentStore {
    suspend fun load(owner: String): PendingBistroMeal?
    suspend fun save(request: PendingBistroMeal): PendingBistroMeal
    suspend fun clear(request: PendingBistroMeal)
}
