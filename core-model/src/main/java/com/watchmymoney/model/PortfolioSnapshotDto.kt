package com.watchmymoney.model

import kotlinx.serialization.Serializable

@Serializable
data class PortfolioSnapshotDto(
    val timestampMillis: Long,
    val baseCurrency: String,
    val totalValue: Double,
    val todayPnLAmount: Double,
    val todayPnLPercent: Double,
    val portfolioHorizons: Map<String, HorizonStatsDto> = emptyMap(),
    val items: List<HoldingItemSnapshotDto> = emptyList()
)

@Serializable
data class HoldingItemSnapshotDto(
    val symbol: String,
    val name: String,
    val shares: Double,
    val nativeCurrency: String,
    val nativeCurrentPrice: Double,
    val holdingValueBaseCurrency: Double,
    val todayPnLAmountBaseCurrency: Double,
    val todayPnLPercent: Double,
    val horizons: Map<String, HorizonStatsDto> = emptyMap()
)

@Serializable
data class HorizonStatsDto(
    val returnPercent: Double,
    val returnAmount: Double,
    val highPrice: Double = 0.0,
    val lowPrice: Double = 0.0
)
