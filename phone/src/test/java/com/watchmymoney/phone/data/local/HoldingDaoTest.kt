package com.watchmymoney.phone.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class HoldingDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: HoldingDao
    private lateinit var historicalDao: HistoricalPriceDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(context)
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.holdingDao()
        historicalDao = db.historicalPriceDao()
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun testInsertAndGetHoldings() = runBlocking {
        val holding = HoldingEntity(
            symbol = "NVDA",
            name = "NVIDIA Corporation",
            shares = 15.0,
            costBasis = 110.5,
            currency = "USD"
        )
        val id = dao.insertHolding(holding)

        val retrieved = dao.getHoldingById(id)
        assertNotNull(retrieved)
        assertEquals("NVDA", retrieved?.symbol)
        assertEquals(15.0, retrieved?.shares ?: 0.0, 0.001)

        val list = dao.getAllHoldings().first()
        assertEquals(1, list.size)
        assertEquals("NVIDIA Corporation", list[0].name)
    }

    @Test
    fun testUpdateHolding() = runBlocking {
        val holding = HoldingEntity(
            symbol = "AAPL",
            name = "Apple Inc.",
            shares = 20.0,
            costBasis = 180.0,
            currency = "USD"
        )
        val id = dao.insertHolding(holding)

        val updated = holding.copy(id = id, shares = 25.0, costBasis = 185.0)
        dao.updateHolding(updated)

        val retrieved = dao.getHoldingBySymbol("AAPL")
        assertEquals(25.0, retrieved?.shares ?: 0.0, 0.001)
        assertEquals(185.0, retrieved?.costBasis ?: 0.0, 0.001)
    }

    @Test
    fun testDeleteHolding() = runBlocking {
        val holding = HoldingEntity(
            symbol = "TSLA",
            name = "Tesla",
            shares = 5.0,
            costBasis = 220.0,
            currency = "USD"
        )
        val id = dao.insertHolding(holding)
        assertEquals(1, dao.getAllHoldingsList().size)

        dao.deleteById(id)
        assertNull(dao.getHoldingById(id))
        assertEquals(0, dao.getAllHoldingsList().size)
    }

    @Test
    fun testHistoricalPriceCacheReplaceAndQuery() = runBlocking {
        val closes = listOf(
            HistoricalPriceEntity("2330.TW", 1729000000L, 950.0, 1730000000000L),
            HistoricalPriceEntity("2330.TW", 1729086400L, 965.0, 1730000000000L)
        )
        historicalDao.replaceClosesForSymbol("2330.TW", closes)

        val cached = historicalDao.getClosesForSymbol("2330.TW")
        assertEquals(2, cached.size)
        assertEquals(950.0, cached[0].closePrice, 0.001)
        assertEquals(965.0, cached[1].closePrice, 0.001)
    }
}
