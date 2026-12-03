package com.pawquest.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class PetCardStatusTest {
    private val cat = PetSpecies("cat", "Cat", 1, "prototype_cat", unlocked = true)
    private val puppy = PetSpecies("puppy", "Puppy", 1, "puppy", unlocked = true)
    private val rabbit = PetSpecies("rabbit", "Rabbit", 1, "rabbit", unlocked = false)
    private val future = PetSpecies("future", "Future", 1, "not_shipped", unlocked = true)

    @Test fun lockedPetsAreNeverOfferedAsAChoice() {
        assertEquals(PetCardStatus.SELECTED, PetUnlockRules.status(cat, "cat"))
        assertEquals(PetCardStatus.AVAILABLE, PetUnlockRules.status(puppy, "cat"))
        assertEquals(PetCardStatus.LOCKED, PetUnlockRules.status(rabbit, "cat"))
        assertEquals(PetCardStatus.NEEDS_UPDATE, PetUnlockRules.status(future, "cat"))
        assertFalse(PetUnlockRules.canSelect(rabbit, 1))
    }

    @Test fun selectedThenAvailableThenLockedKeepingServerOrderWithinGroups() {
        val capybara = PetSpecies("capybara", "Capybara", 1, "capybara", unlocked = false)
        val order = PetUnlockRules.displayOrder(listOf(rabbit, puppy, capybara, cat), "cat").map { it.code }
        assertEquals(listOf("cat", "puppy", "rabbit", "capybara"), order)
    }
}
