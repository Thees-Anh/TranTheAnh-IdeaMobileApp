package com.pawquest.di

import com.pawquest.domain.model.ConnectionStatus
import kotlin.test.Test
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * The offline banner only appears if the UI reads the same ConnectionStatus the repositories
 * write to. The Android setup creates one instance and hands it to both.
 */
class ConnectionStatusWiringTest {
    @Test fun containerServesTheInstanceTheRepositoriesWereGiven() {
        val shared = ConnectionStatus()
        val container = createAppContainer(connection = shared)
        try {
            assertSame(shared, container.koin.get<ConnectionStatus>())
            assertSame(shared, container.koin.get<ConnectionStatus>(), "one instance for the whole app")
        } finally {
            container.close()
        }
    }

    @Test fun separateContainersDoNotShareState() {
        val first = createAppContainer()
        val second = createAppContainer()
        try {
            val a = first.koin.get<ConnectionStatus>()
            val b = second.koin.get<ConnectionStatus>()
            assertNotSame(a, b)
            a.usingCache(null)
            assertNull(b.offlineDataFrom.value)
        } finally {
            first.close(); second.close()
        }
    }
}
