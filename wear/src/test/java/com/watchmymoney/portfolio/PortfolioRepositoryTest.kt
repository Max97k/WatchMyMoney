package com.watchmymoney.portfolio

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.watchmymoney.model.HoldingItemSnapshotDto
import com.watchmymoney.model.HorizonStatsDto
import com.watchmymoney.model.PortfolioSnapshotDto
import com.watchmymoney.portfolio.data.PortfolioRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PortfolioRepositoryTest {

    // shortcut: Windows JVM FileStorage.renameTo fails on overwrite (b/203087070); use in-memory DataStore for repo unit tests.
    private fun createDataStore(): DataStore<Preferences> = object : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        private val mutex = Mutex()
        override val data: Flow<Preferences> = state
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            mutex.withLock { transform(state.value).also { state.value = it } }
    }

    private val sampleSnapshot = PortfolioSnapshotDto(
        timestampMillis = 1000000L,
        baseCurrency = "USD",
        totalValue = 150000.0,
        todayPnLAmount = 3500.0,
        todayPnLPercent = 2.39,
        portfolioHorizons = mapOf(
            "1D" to HorizonStatsDto(returnPercent = 2.39, returnAmount = 3500.0),
            "1M" to HorizonStatsDto(returnPercent = 8.5, returnAmount = 11700.0)
        ),
        items = listOf(
            HoldingItemSnapshotDto(
                symbol = "AAPL",
                name = "Apple",
                shares = 100.0,
                nativeCurrency = "USD",
                nativeCurrentPrice = 220.0,
                holdingValueBaseCurrency = 22000.0,
                todayPnLAmountBaseCurrency = 440.0,
                todayPnLPercent = 2.04
            )
        )
    )

    @Test
    fun testDefaultSnapshotIsNull() = runTest {
        val repository = PortfolioRepository(createDataStore())
        val snapshot = repository.getSnapshot()
        assertNull(snapshot)
    }

    @Test
    fun testSaveAndRetrieveSnapshot() = runTest {
        val repository = PortfolioRepository(createDataStore())
        repository.saveSnapshot(sampleSnapshot)

        val retrieved = repository.getSnapshot()
        assertNotNull(retrieved)
        assertEquals("USD", retrieved!!.baseCurrency)
        assertEquals(150000.0, retrieved.totalValue, 0.001)
        assertEquals(2.39, retrieved.todayPnLPercent, 0.001)
        assertEquals(1, retrieved.items.size)
        assertEquals("AAPL", retrieved.items[0].symbol)
        assertEquals(2.04, retrieved.items[0].todayPnLPercent, 0.001)
    }

    @Test
    fun testCorruptJsonReturnsNull() = runTest {
        val repository = PortfolioRepository(createDataStore())
        repository.saveSnapshotJson("{invalid_json: true}")

        val retrieved = repository.snapshotFlow.first()
        assertNull(retrieved)
    }

    @Test
    fun testClearSnapshot() = runTest {
        val repository = PortfolioRepository(createDataStore())
        repository.saveSnapshot(sampleSnapshot)
        assertNotNull(repository.getSnapshot())

        repository.clear()
        assertNull(repository.getSnapshot())
    }

    @Test
    fun testFormatRelativeTime() {
        val repository = PortfolioRepository(createDataStore())
        val now = 10_000_000L

        // 30 seconds ago
        assertEquals("Just now", repository.formatRelativeTime(now - 30_000L, currentMillis = now))

        // 15 minutes ago
        assertEquals("15m ago", repository.formatRelativeTime(now - 15 * 60 * 1000L, currentMillis = now))

        // 3 hours ago
        assertEquals("3h ago", repository.formatRelativeTime(now - 3 * 3600 * 1000L, currentMillis = now))

        // 4 days ago
        assertEquals("4d ago", repository.formatRelativeTime(now - 4 * 86400 * 1000L, currentMillis = now))
    }
}
