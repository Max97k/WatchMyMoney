package com.watchmymoney.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class PortfolioSnapshotDtoTest {

    @Test
    fun testSerializationRoundTrip() {
        val horizonMap = mapOf(
            "1D" to HorizonStatsDto(returnPercent = 2.5, returnAmount = 150.0),
            "1M" to HorizonStatsDto(returnPercent = 8.4, returnAmount = 520.0)
        )
        val holding = HoldingItemSnapshotDto(
            symbol = "NVDA",
            name = "NVIDIA Corporation",
            shares = 10.0,
            nativeCurrency = "USD",
            nativeCurrentPrice = 120.0,
            holdingValueBaseCurrency = 1200.0,
            todayPnLAmountBaseCurrency = 30.0,
            todayPnLPercent = 2.5,
            horizons = horizonMap
        )
        val snapshot = PortfolioSnapshotDto(
            timestampMillis = 1730000000000L,
            baseCurrency = "USD",
            totalValue = 1200.0,
            todayPnLAmount = 30.0,
            todayPnLPercent = 2.5,
            portfolioHorizons = horizonMap,
            items = listOf(holding)
        )

        val json = Json.encodeToString(snapshot)
        val decoded = Json.decodeFromString<PortfolioSnapshotDto>(json)

        assertEquals(snapshot.timestampMillis, decoded.timestampMillis)
        assertEquals(snapshot.totalValue, decoded.totalValue, 0.001)
        assertEquals(1, decoded.items.size)
        assertEquals("NVDA", decoded.items[0].symbol)
        assertEquals("USD", decoded.items[0].nativeCurrency)
        assertEquals(2.5, decoded.portfolioHorizons["1D"]?.returnPercent ?: 0.0, 0.001)
    }
}
