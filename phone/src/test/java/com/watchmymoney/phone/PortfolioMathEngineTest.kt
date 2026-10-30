package com.watchmymoney.phone

import com.watchmymoney.phone.data.local.HoldingEntity
import com.watchmymoney.phone.data.remote.DailyClose
import com.watchmymoney.phone.data.remote.StockQuote
import com.watchmymoney.phone.logic.PortfolioMathEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PortfolioMathEngineTest {

    private val fixedTime = 1730000000000L
    private val mathEngine = PortfolioMathEngine(currentTimeProvider = { fixedTime })

    @Test
    fun testEmptyHoldingsReturnsZeroTotals() {
        val snapshot = mathEngine.calculateSnapshot(
            holdings = emptyList(),
            quotes = emptyMap(),
            fxRates = emptyMap(),
            baseCurrency = "USD"
        )

        assertEquals(0.0, snapshot.totalValue, 0.001)
        assertEquals(0.0, snapshot.todayPnLAmount, 0.001)
        assertEquals(0.0, snapshot.todayPnLPercent, 0.001)
        assertEquals(0, snapshot.items.size)
    }

    @Test
    fun testSingleAssetUSDCalculation() {
        val holdings = listOf(
            HoldingEntity(
                id = 1,
                symbol = "NVDA",
                name = "NVIDIA",
                shares = 10.0,
                costBasis = 100.0,
                currency = "USD"
            )
        )

        val quotes = mapOf(
            "NVDA" to StockQuote(
                currentPrice = 120.0,
                previousClose = 110.0,
                todayPnLPercent = 9.09,
                historicalCloses = listOf(
                    DailyClose(timestampSeconds = 1729000000L, closePrice = 100.0), // 3D
                    DailyClose(timestampSeconds = 1728000000L, closePrice = 90.0)   // 5D
                )
            )
        )

        val snapshot = mathEngine.calculateSnapshot(
            holdings = holdings,
            quotes = quotes,
            fxRates = mapOf("USD" to 1.0),
            baseCurrency = "USD"
        )

        // totalValue = 10 shares * 120 = 1200
        assertEquals(1200.0, snapshot.totalValue, 0.001)
        // todayChange = 120 - 110 = 10 per share -> 100 total
        assertEquals(100.0, snapshot.todayPnLAmount, 0.001)
        // today % = (100 / (1200 - 100)) * 100 = 100 / 1100 = 9.0909%
        assertEquals(9.0909, snapshot.todayPnLPercent, 0.01)

        val item = snapshot.items[0]
        assertEquals("NVDA", item.symbol)
        assertEquals(1200.0, item.holdingValueBaseCurrency, 0.001)
        assertEquals(100.0, item.todayPnLAmountBaseCurrency, 0.001)

        val h1D = item.horizons["1D"]
        assertNotNull(h1D)
        assertEquals(9.0909, h1D!!.returnPercent, 0.01)
        assertEquals(100.0, h1D.returnAmount, 0.001)
    }

    @Test
    fun testMultiCurrencyFXConversion() {
        val holdings = listOf(
            HoldingEntity(
                id = 1,
                symbol = "2330.TW",
                name = "TSMC",
                shares = 1000.0,
                costBasis = 900.0,
                currency = "TWD"
            )
        )

        val quotes = mapOf(
            "2330.TW" to StockQuote(
                currentPrice = 960.0,
                previousClose = 920.0,
                todayPnLPercent = 4.35
            )
        )

        // 1 USD = 32.0 TWD
        val fxRates = mapOf("USD" to 1.0, "TWD" to 32.0)

        val snapshot = mathEngine.calculateSnapshot(
            holdings = holdings,
            quotes = quotes,
            fxRates = fxRates,
            baseCurrency = "USD"
        )

        // 1000 shares * 960 TWD = 960,000 TWD / 32 = 30,000 USD
        assertEquals(30000.0, snapshot.totalValue, 0.001)
        // todayChangeNative = 960 - 920 = 40 TWD * 1000 = 40,000 TWD / 32 = 1250 USD
        assertEquals(1250.0, snapshot.todayPnLAmount, 0.001)

        val item = snapshot.items[0]
        assertEquals("TWD", item.nativeCurrency)
        assertEquals(960.0, item.nativeCurrentPrice, 0.001)
        assertEquals(30000.0, item.holdingValueBaseCurrency, 0.001)
        assertEquals(1250.0, item.todayPnLAmountBaseCurrency, 0.001)
    }
}
