package com.pawquest.domain.usecase

import com.pawquest.domain.model.EquipmentSlot
import com.pawquest.domain.model.FurnitureSlot
import com.pawquest.domain.model.PendingBistroMeal
import com.pawquest.domain.model.PendingPurchase
import com.pawquest.domain.model.PurchaseRequest
import com.pawquest.domain.repository.EquipmentRepository
import com.pawquest.domain.repository.InMemoryPendingPurchaseStore
import com.pawquest.domain.repository.InventoryRepository
import com.pawquest.domain.repository.ItemRepository
import com.pawquest.domain.repository.PendingPurchaseStore
import com.pawquest.domain.repository.PetRepository
import com.pawquest.domain.repository.ProgressRepository
import com.pawquest.domain.repository.QuestSessionRepository
import com.pawquest.domain.repository.RoomRepository
import kotlinx.datetime.LocalDate

/*
 * Use cases for screens that previously reached repositories directly. Each one is the only
 * door a ViewModel has to its feature's data; the server stays the authority for every grant.
 */

/** Owned items, worn accessories and placed furniture. */
class ManageInventory(
    private val inventory: InventoryRepository,
    private val equipment: EquipmentRepository,
    private val room: RoomRepository,
) {
    suspend fun items() = inventory.getInventory()
    suspend fun equipment() = equipment.getEquipment()
    suspend fun room() = room.getRoom()
    /** Null [itemId] takes the slot's accessory off. */
    suspend fun setEquipment(slot: EquipmentSlot, itemId: String?) =
        if (itemId != null) EquipItem(equipment)(slot, itemId) else UnequipItem(equipment)(slot)
    /** Null [itemId] stores the slot's furniture. */
    suspend fun setFurniture(slot: FurnitureSlot, itemId: String?) =
        if (itemId != null) PlaceFurniture(room)(slot, itemId) else StoreFurniture(room)(slot)
}

/** Habit calendar, streaks and celebration acknowledgements. */
class ManageProgress(private val repository: ProgressRepository) {
    suspend fun snapshot(month: LocalDate? = null) = repository.snapshot(month)
    suspend fun acknowledge(eventId: String) = repository.acknowledge(eventId)
}

/** Read-only view of which quests are finished and how many rewards today already used. */
class TrackQuestCompletions(private val sessions: QuestSessionRepository) {
    suspend fun dailyRewardCount() = sessions.dailyRewardCount()
    suspend fun completed(dailyIds: Collection<String>, oneTimeIds: Collection<String>, today: LocalDate) =
        sessions.completedQuests(dailyIds, oneTimeIds, today)
}

/** Catalog and purchases. A purchase is journaled before sending so a timeout retries with the same key. */
class ManageShop(
    private val items: ItemRepository,
    private val pending: PendingPurchaseStore = InMemoryPendingPurchaseStore(),
) {
    private val purchaseItem = PurchaseItem(items)
    suspend fun catalog() = items.getItems()
    suspend fun purchase(request: PurchaseRequest) = purchaseItem(request)
    suspend fun pendingPurchase(owner: String) = pending.load(owner)
    /** Returns the already journaled purchase if one exists; never replaces it. */
    suspend fun remember(purchase: PendingPurchase) = pending.save(purchase)
    suspend fun forget(purchase: PendingPurchase) = pending.clear(purchase)
}

/** PawQuest Bistro menu and meals. The meal intent is journaled before the server feeds the pet. */
class ManageBistro(private val pets: PetRepository) {
    suspend fun menu() = pets.bistroMenu()
    suspend fun pendingMeal(owner: String) = pets.pendingMeal(owner)
    suspend fun remember(meal: PendingBistroMeal) = pets.saveMeal(meal)
    suspend fun feed(meal: PendingBistroMeal) = pets.bistroFeed(meal)
    suspend fun forget(meal: PendingBistroMeal) = pets.clearMeal(meal)
}
