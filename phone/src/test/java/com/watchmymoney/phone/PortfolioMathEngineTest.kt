package com.watchmymoney.phone

import com.watchmymoney.model.WearSyncConstants
import com.watchmymoney.phone.data.local.HoldingEntity
import com.watchmymoney.phone.data.remote.DailyClose
import com.watchmymoney.phone.data.remote.StockQuote
import com.watchmymoney.phone.logic.PortfolioMathEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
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
        assertEquals(0.0, snapshot.totalCostBasis, 0.001)
        assertEquals(0.0, snapshot.totalReturnAmount, 0.001)
        assertEquals(0.0, snapshot.totalReturnRate, 0.001)
        assertEquals(0.0, snapshot.todayPnLAmount, 0.001)
        assertEquals(0.0, snapshot.todayPnLPercent, 0.001)
        assertEquals(0, snapshot.items.size)
    }

    @Test
    fun testSingleAssetUSDCalculationAndUnrealizedCostBasis() {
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
                    DailyClose(timestampSeconds = 1726000000L, closePrice = 80.0),  // 5 sessions ago
                    DailyClose(timestampSeconds = 1727000000L, closePrice = 90.0),  // 4 sessions ago
                    DailyClose(timestampSeconds = 1728000000L, closePrice = 96.0),  // 3 sessions ago (3D)
                    DailyClose(timestampSeconds = 1729000000L, closePrice = 105.0), // 2 sessions ago
                    DailyClose(timestampSeconds = 1729500000L, closePrice = 110.0), // 1 session ago (prevClose)
                    DailyClose(timestampSeconds = 1730000000L, closePrice = 120.0)  // Today's live close tail
                )
            )
        )

        val snapshot = mathEngine.calculateSnapshot(
            holdings = holdings,
            quotes = quotes,
            fxRates = mapOf("USD" to 1.0),
            baseCurrency = "USD",
            colorConvention = WearSyncConstants.COLOR_CONVENTION_TW,
            preferredMetric = WearSyncConstants.METRIC_TOTAL
        )

        // totalValue = 10 shares * 120 = 1200
        assertEquals(1200.0, snapshot.totalValue, 0.001)
        // totalCostBasis = 10 shares * 100 = 1000
        assertEquals(1000.0, snapshot.totalCostBasis, 0.001)
        // totalReturnAmount = 1200 - 1000 = +200 (+20%)
        assertEquals(200.0, snapshot.totalReturnAmount, 0.001)
        assertEquals(20.0, snapshot.totalReturnRate, 0.001)

        // todayChange = 120 - 110 = 10 per share -> 100 total (+9.0909%)
        assertEquals(100.0, snapshot.todayPnLAmount, 0.001)
        assertEquals(9.0909, snapshot.todayPnLPercent, 0.01)

        val item = snapshot.items[0]
        assertEquals("NVDA", item.symbol)
        assertEquals(1200.0, item.holdingValueBaseCurrency, 0.001)
        assertEquals(1000.0, item.costBasisValueBaseCurrency, 0.001)
        assertEquals(200.0, item.unrealizedPnLAmountBaseCurrency, 0.001)
        assertEquals(20.0, item.unrealizedPnLPercent, 0.001)

        // Verify Total Horizon
        val hTotal = item.horizons[WearSyncConstants.HORIZON_TOTAL]
        assertNotNull(hTotal)
        assertEquals(20.0, hTotal!!.returnPercent, 0.001)
        assertEquals(200.0, hTotal.returnAmount, 0.001)

        // Verify 1D Horizon
        val h1D = item.horizons["1D"]
        assertNotNull(h1D)
        assertEquals(9.0909, h1D!!.returnPercent, 0.01)
        assertEquals(100.0, h1D.returnAmount, 0.001)

        // Verify 3D Horizon (priorCloses stripped trailing 120.0, so 3 sessions ago is 96.0 -> (120-96)/96 = +25%)
        val h3D = item.horizons["3D"]
        assertNotNull(h3D)
        assertEquals(25.0, h3D!!.returnPercent, 0.01)
        assertEquals(240.0, h3D.returnAmount, 0.001)
        assertFalse(h3D.isPartialHistory)

        // Verify 1M Horizon is flagged as partial history since only 5 prior closes exist
        val h1M = item.horizons["1M"]
        assertNotNull(h1M)
        assertTrue(h1M!!.isPartialHistory)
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
        // Cost basis = 1000 * 900 TWD = 900,000 TWD / 32 = 28,125 USD
        assertEquals(28125.0, snapshot.totalCostBasis, 0.001)
        // Unrealized return = 30,000 - 28,125 = 1,875 USD (+6.6667%)
        assertEquals(1875.0, snapshot.totalReturnAmount, 0.001)
        assertEquals(6.6667, snapshot.totalReturnRate, 0.01)

        // todayChangeNative = 960 - 920 = 40 TWD * 1000 = 40,000 TWD / 32 = 1250 USD
        assertEquals(1250.0, snapshot.todayPnLAmount, 0.001)

        val item = snapshot.items[0]
        assertEquals("TWD", item.nativeCurrency)
        assertEquals(960.0, item.nativeCurrentPrice, 0.001)
        assertEquals(30000.0, item.holdingValueBaseCurrency, 0.001)
        assertEquals(1250.0, item.todayPnLAmountBaseCurrency, 0.001)
    }
}
