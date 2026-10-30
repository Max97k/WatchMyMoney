package com.watchmymoney.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PortfolioSnapshotDtoTest {

    @Test
    fun testSerializationRoundTripWithExtendedMetrics() {
        val horizonMap = mapOf(
            "Total" to HorizonStatsDto(returnPercent = 20.0, returnAmount = 200.0),
            "1D" to HorizonStatsDto(returnPercent = 2.5, returnAmount = 150.0),
            "1M" to HorizonStatsDto(returnPercent = 8.4, returnAmount = 520.0, isPartialHistory = true)
        )
        val holding = HoldingItemSnapshotDto(
            symbol = "NVDA",
            name = "NVIDIA Corporation",
            shares = 10.5,
            nativeCurrency = "USD",
            nativeCurrentPrice = 120.0,
            nativeCostBasis = 100.0,
            holdingValueBaseCurrency = 1260.0,
            costBasisValueBaseCurrency = 1050.0,
            unrealizedPnLAmountBaseCurrency = 210.0,
            unrealizedPnLPercent = 20.0,
            todayPnLAmountBaseCurrency = 30.0,
            todayPnLPercent = 2.5,
            horizons = horizonMap
        )
        val snapshot = PortfolioSnapshotDto(
            timestampMillis = 1730000000000L,
            baseCurrency = "TWD",
            totalValue = 40320.0,
            todayPnLAmount = 960.0,
            todayPnLPercent = 2.5,
            totalCostBasis = 33600.0,
            totalReturnAmount = 6720.0,
            totalReturnRate = 20.0,
            colorConvention = WearSyncConstants.COLOR_CONVENTION_TW,
            preferredMetric = WearSyncConstants.METRIC_TOTAL,
            isMarketOpen = true,
            portfolioHorizons = horizonMap,
            items = listOf(holding)
        )

        val json = Json.encodeToString(snapshot)
        val decoded = Json.decodeFromString<PortfolioSnapshotDto>(json)

        assertEquals(snapshot.timestampMillis, decoded.timestampMillis)
        assertEquals("TWD", decoded.baseCurrency)
        assertEquals(snapshot.totalValue, decoded.totalValue, 0.001)
        assertEquals(snapshot.totalCostBasis, decoded.totalCostBasis, 0.001)
        assertEquals(snapshot.totalReturnAmount, decoded.totalReturnAmount, 0.001)
        assertEquals(snapshot.totalReturnRate, decoded.totalReturnRate, 0.001)
        assertEquals("TW", decoded.colorConvention)
        assertEquals("TOTAL", decoded.preferredMetric)
        assertTrue(decoded.isMarketOpen)
        assertEquals(1, decoded.items.size)
        assertEquals("NVDA", decoded.items[0].symbol)
        assertEquals(10.5, decoded.items[0].shares, 0.001)
        assertEquals(210.0, decoded.items[0].unrealizedPnLAmountBaseCurrency, 0.001)
        assertEquals(2.5, decoded.portfolioHorizons["1D"]?.returnPercent ?: 0.0, 0.001)
        assertTrue(decoded.portfolioHorizons["1M"]?.isPartialHistory == true)
    }

    @Test
    fun testCurrencyInferenceAndShareFormatting() {
        assertEquals("TWD", WearSyncConstants.inferCurrencyFromSymbol("2330.TW"))
        assertEquals("TWD", WearSyncConstants.inferCurrencyFromSymbol("6488.TWO"))
        assertEquals("JPY", WearSyncConstants.inferCurrencyFromSymbol("7203.T"))
        assertEquals("USD", WearSyncConstants.inferCurrencyFromSymbol("NVDA", "USD"))

        assertEquals("1,000", WearSyncConstants.formatShares(1000.0))
        assertEquals("10.5", WearSyncConstants.formatShares(10.5))
        assertEquals("0.125", WearSyncConstants.formatShares(0.125))
    }
}
